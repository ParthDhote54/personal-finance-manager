-- Run with psql -v ON_ERROR_STOP=1 -f benchmarks/report-query.sql
-- Use a disposable PostgreSQL database. All objects are temporary.
BEGIN;
CREATE TEMP TABLE report_benchmark (
    user_id bigint NOT NULL,
    category_id integer NOT NULL,
    type text NOT NULL,
    date date NOT NULL,
    amount numeric(12,2) NOT NULL
) ON COMMIT DROP;

-- Deterministic workload: 100,000 rows, 10 users and 10 years.
INSERT INTO report_benchmark
SELECT 1 + (n % 10),
       1 + ((n / 10) % 7),
       CASE WHEN (n / 70) % 2 = 0 THEN 'INCOME' ELSE 'EXPENSE' END,
       DATE '2018-01-01' + ((n * 37 + n / 10) % 3653)::integer,
       (100 + n % 5000)::numeric / 100
FROM generate_series(0, 99999) AS g(n);

CREATE INDEX report_benchmark_user_date_idx ON report_benchmark(user_id, date);
ANALYZE report_benchmark;

-- Check both query forms return identical aggregates for month and year.
DO $$
DECLARE
    period_start date;
    period_end date;
BEGIN
    FOR period_start, period_end IN
        SELECT DATE '2024-02-01', DATE '2024-03-01'
        UNION ALL SELECT DATE '2024-01-01', DATE '2025-01-01'
    LOOP
        IF EXISTS (
            WITH baseline AS (
                SELECT category_id, type, sum(amount) AS total
                FROM report_benchmark
                WHERE user_id = 1
                  AND EXTRACT(YEAR FROM date) = EXTRACT(YEAR FROM period_start)
                  AND (period_end = (period_start + INTERVAL '1 year')::date
                       OR EXTRACT(MONTH FROM date) = EXTRACT(MONTH FROM period_start))
                GROUP BY category_id, type
            ), candidate AS (
                SELECT category_id, type, sum(amount) AS total
                FROM report_benchmark
                WHERE user_id = 1 AND date >= period_start AND date < period_end
                GROUP BY category_id, type
            )
            (SELECT * FROM baseline EXCEPT ALL SELECT * FROM candidate)
            UNION ALL
            (SELECT * FROM candidate EXCEPT ALL SELECT * FROM baseline)
        ) THEN
            RAISE EXCEPTION 'Aggregation mismatch: % to %', period_start, period_end;
        END IF;
    END LOOP;
    RAISE NOTICE 'Monthly and yearly aggregate comparisons passed';
END $$;

-- Compare plan shape, buffers, planning and execution time.
-- Repeat in both orders; do not infer production latency from one run.
\echo Monthly baseline
EXPLAIN (ANALYZE, BUFFERS)
SELECT category_id, type, sum(amount) FROM report_benchmark
WHERE user_id = 1 AND EXTRACT(YEAR FROM date) = 2024 AND EXTRACT(MONTH FROM date) = 2
GROUP BY category_id, type;
\echo Monthly candidate
EXPLAIN (ANALYZE, BUFFERS)
SELECT category_id, type, sum(amount) FROM report_benchmark
WHERE user_id = 1 AND date >= DATE '2024-02-01' AND date < DATE '2024-03-01'
GROUP BY category_id, type;
\echo Yearly baseline
EXPLAIN (ANALYZE, BUFFERS)
SELECT category_id, type, sum(amount) FROM report_benchmark
WHERE user_id = 1 AND EXTRACT(YEAR FROM date) = 2024
GROUP BY category_id, type;
\echo Yearly candidate
EXPLAIN (ANALYZE, BUFFERS)
SELECT category_id, type, sum(amount) FROM report_benchmark
WHERE user_id = 1 AND date >= DATE '2024-01-01' AND date < DATE '2025-01-01'
GROUP BY category_id, type;
ROLLBACK;
