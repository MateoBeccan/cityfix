\set ON_ERROR_STOP on
BEGIN;
DO $guard$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_database
        WHERE datname = current_database() AND starts_with(datname, 'cityfix_demo_')
          AND shobj_description(oid, 'pg_database') = 'CityFix demo sandbox only'
    ) THEN
        RAISE EXCEPTION 'Se requiere una base demo marcada';
    END IF;
    IF EXISTS (SELECT 1 FROM public.usuarios) OR EXISTS (SELECT 1 FROM public.reclamos) THEN
        RAISE EXCEPTION 'La base demo contiene datos convencionales';
    END IF;
END
$guard$;
SELECT format('REVOKE ALL ON DATABASE %I FROM PUBLIC', current_database()) \gexec
SELECT format('GRANT CONNECT ON DATABASE %I TO cityfix_demo_runtime', current_database()) \gexec
REVOKE CREATE ON SCHEMA public FROM PUBLIC;
GRANT USAGE ON SCHEMA public, cityfix_demo TO cityfix_demo_runtime;
GRANT SELECT ON public.usuarios, public.reclamos TO cityfix_demo_runtime;
-- PostgreSQL requires UPDATE privilege on at least one column for SELECT FOR UPDATE.
GRANT SELECT, UPDATE (singleton) ON cityfix_demo.admission TO cityfix_demo_runtime;
GRANT SELECT, INSERT, UPDATE, DELETE ON
    cityfix_demo.sessions, cityfix_demo.claims, cityfix_demo.reactions
    TO cityfix_demo_runtime;
GRANT SELECT, INSERT, DELETE ON cityfix_demo.actors TO cityfix_demo_runtime;
GRANT SELECT, INSERT, DELETE, UPDATE (enabled) ON cityfix_demo.categories TO cityfix_demo_runtime;
GRANT SELECT, INSERT ON cityfix_demo.comments, cityfix_demo.history TO cityfix_demo_runtime;
GRANT SELECT, INSERT, UPDATE (is_read) ON cityfix_demo.notifications TO cityfix_demo_runtime;
GRANT USAGE ON ALL SEQUENCES IN SCHEMA cityfix_demo TO cityfix_demo_runtime;
COMMIT;
