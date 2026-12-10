-- Operator-only PostgreSQL 17 setup for #42. Not an application Flyway migration.
-- Run against vampiredatabase as the existing bootstrap administrator, with ON_ERROR_STOP.
SET ROLE NONE;
SET log_statement = 'none';
SET log_min_error_statement = 'panic';
SET log_parameter_max_length = 0;
SET log_parameter_max_length_on_error = 0;
BEGIN;
SET LOCAL lock_timeout = '10s';
DO $guard$
BEGIN
  IF current_database() <> 'vampiredatabase' OR NOT (SELECT rolsuper FROM pg_roles WHERE rolname=current_user) THEN
    RAISE EXCEPTION 'Requires the application database and an operator superuser';
  END IF;
END $guard$;

DO $roles$
DECLARE item text;
BEGIN
  FOREACH item IN ARRAY ARRAY['vd_app_admin','vd_audit_owner','sethani','veerybird'] LOOP
    IF EXISTS (SELECT FROM pg_roles WHERE rolname=item) THEN
      IF shobj_description((SELECT oid FROM pg_roles WHERE rolname=item),'pg_authid') IS DISTINCT FROM 'Vampire Database managed access #42' THEN
        RAISE EXCEPTION 'Refusing to alter unmanaged role %', item;
      END IF;
    ELSE
      EXECUTE format('CREATE ROLE %I NOLOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION NOBYPASSRLS',item);
      EXECUTE format('COMMENT ON ROLE %I IS %L',item,'Vampire Database managed access #42');
    END IF;
    EXECUTE format('ALTER ROLE %I NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION NOBYPASSRLS INHERIT', item);
  END LOOP;
END $roles$;
GRANT vd_app_admin TO vampire, sethani, veerybird WITH ADMIN FALSE;
ALTER DATABASE vampiredatabase OWNER TO vd_app_admin;
ALTER SCHEMA public OWNER TO vd_app_admin;

-- Transfer only this database's application objects; REASSIGN OWNED would also
-- affect shared objects such as the bootstrap postgres database.
DO $owners$
DECLARE item record;
BEGIN
  FOR item IN SELECT c.oid, n.nspname, c.relname, c.relkind FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace
    WHERE n.nspname='public' AND c.relkind IN ('r','p','v','m','S','f') AND c.relowner='vampire'::regrole
      AND NOT EXISTS (SELECT FROM pg_depend d WHERE d.classid='pg_class'::regclass AND d.objid=c.oid AND d.deptype='e')
    ORDER BY CASE WHEN c.relkind='S' THEN 1 ELSE 0 END, c.oid
  LOOP
    -- Table ownership also transfers its owned sequences. Skip those already changed.
    IF (SELECT relowner FROM pg_class WHERE oid=item.oid) = 'vampire'::regrole THEN
      EXECUTE format('ALTER %s %I.%I OWNER TO vd_app_admin',
        CASE item.relkind WHEN 'v' THEN 'VIEW' WHEN 'm' THEN 'MATERIALIZED VIEW' WHEN 'S' THEN 'SEQUENCE'
          WHEN 'f' THEN 'FOREIGN TABLE' ELSE 'TABLE' END, item.nspname,item.relname);
    END IF;
  END LOOP;
  FOR item IN SELECT p.oid::regprocedure AS identity, p.prokind FROM pg_proc p JOIN pg_namespace n ON n.oid=p.pronamespace
    WHERE n.nspname='public' AND p.proowner='vampire'::regrole
      AND NOT EXISTS (SELECT FROM pg_depend d WHERE d.classid='pg_proc'::regclass AND d.objid=p.oid AND d.deptype='e')
  LOOP
    EXECUTE format('ALTER %s %s OWNER TO vd_app_admin', CASE item.prokind WHEN 'p' THEN 'PROCEDURE' WHEN 'a' THEN 'AGGREGATE' ELSE 'FUNCTION' END,item.identity);
  END LOOP;
END $owners$;

-- All normal application/developer DDL uses the shared non-login owner, while
-- session_user remains the authenticated individual for attribution.
ALTER ROLE vampire IN DATABASE vampiredatabase SET role = 'vd_app_admin';
ALTER ROLE sethani IN DATABASE vampiredatabase SET role = 'vd_app_admin';
ALTER ROLE veerybird IN DATABASE vampiredatabase SET role = 'vd_app_admin';
DO $settings$
DECLARE item text;
BEGIN
  FOREACH item IN ARRAY ARRAY['sethani','veerybird'] LOOP
    EXECUTE format('ALTER ROLE %I IN DATABASE vampiredatabase SET log_statement = %L',item,'none');
    EXECUTE format('ALTER ROLE %I IN DATABASE vampiredatabase SET log_min_error_statement = %L',item,'panic');
    EXECUTE format('ALTER ROLE %I IN DATABASE vampiredatabase SET log_parameter_max_length = 0',item);
    EXECUTE format('ALTER ROLE %I IN DATABASE vampiredatabase SET log_parameter_max_length_on_error = 0',item);
  END LOOP;
END $settings$;

CREATE SCHEMA IF NOT EXISTS vd_audit AUTHORIZATION vd_audit_owner;
ALTER SCHEMA vd_audit OWNER TO vd_audit_owner;
CREATE TABLE IF NOT EXISTS vd_audit.events (
  id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  occurred_at timestamptz NOT NULL DEFAULT clock_timestamp(),
  actor name NOT NULL,
  active_role text NOT NULL,
  operation text NOT NULL,
  object_type text NOT NULL,
  schema_name text,
  object_identity text,
  backend_pid integer NOT NULL DEFAULT pg_backend_pid(),
  transaction_id text NOT NULL DEFAULT pg_current_xact_id()::text
);
ALTER TABLE vd_audit.events OWNER TO vd_audit_owner;
REVOKE ALL ON SCHEMA vd_audit FROM PUBLIC;
REVOKE ALL ON ALL TABLES IN SCHEMA vd_audit FROM PUBLIC;
REVOKE ALL ON ALL SEQUENCES IN SCHEMA vd_audit FROM PUBLIC;
GRANT USAGE ON SCHEMA vd_audit TO vd_app_admin;
GRANT SELECT ON ALL TABLES IN SCHEMA vd_audit TO vd_app_admin;
GRANT SELECT ON ALL SEQUENCES IN SCHEMA vd_audit TO vd_app_admin;
GRANT USAGE ON SCHEMA public TO vd_audit_owner;
GRANT TRIGGER ON ALL TABLES IN SCHEMA public TO vd_audit_owner;
DO $defaults$
DECLARE item text;
BEGIN
  FOREACH item IN ARRAY ARRAY['vd_app_admin','vampire','sethani','veerybird'] LOOP
    EXECUTE format('ALTER DEFAULT PRIVILEGES FOR ROLE %I GRANT TRIGGER ON TABLES TO vd_audit_owner',item);
    EXECUTE format('ALTER DEFAULT PRIVILEGES FOR ROLE %I GRANT USAGE ON SCHEMAS TO vd_audit_owner',item);
  END LOOP;
END $defaults$;

CREATE OR REPLACE FUNCTION vd_audit.record_data_change() RETURNS trigger
LANGUAGE plpgsql SECURITY DEFINER SET search_path = pg_catalog, vd_audit AS $body$
BEGIN
  IF session_user IN ('sethani','veerybird') THEN
    INSERT INTO vd_audit.events(actor,active_role,operation,object_type,schema_name,object_identity)
      VALUES(session_user,coalesce(nullif(current_setting('role'),'none'),session_user),TG_OP,'table',TG_TABLE_SCHEMA,
        format('%I.%I',TG_TABLE_SCHEMA,TG_TABLE_NAME));
  END IF;
  RETURN NULL;
END $body$;
ALTER FUNCTION vd_audit.record_data_change() OWNER TO vd_audit_owner;
REVOKE ALL ON FUNCTION vd_audit.record_data_change() FROM PUBLIC;

CREATE OR REPLACE FUNCTION vd_audit.enroll_table(relation oid) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = pg_catalog, vd_audit AS $body$
DECLARE target record;
BEGIN
  SELECT n.nspname,c.relname INTO target FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace
    WHERE c.oid=relation AND c.relkind IN ('r','p') AND n.nspname NOT IN ('pg_catalog','information_schema','vd_audit')
      AND n.nspname NOT LIKE 'pg_%';
  IF FOUND AND NOT EXISTS (SELECT FROM pg_trigger WHERE tgrelid=relation AND tgname='vd_developer_changes') THEN
    EXECUTE format('CREATE TRIGGER vd_developer_changes AFTER INSERT OR UPDATE OR DELETE OR TRUNCATE ON %I.%I FOR EACH STATEMENT EXECUTE FUNCTION vd_audit.record_data_change()',target.nspname,target.relname);
  END IF;
END $body$;
ALTER FUNCTION vd_audit.enroll_table(oid) OWNER TO vd_audit_owner;
REVOKE ALL ON FUNCTION vd_audit.enroll_table(oid) FROM PUBLIC;

CREATE OR REPLACE FUNCTION vd_audit.record_ddl() RETURNS event_trigger
LANGUAGE plpgsql SECURITY DEFINER SET search_path = pg_catalog, vd_audit AS $body$
DECLARE item record;
BEGIN
  FOR item IN SELECT * FROM pg_event_trigger_ddl_commands() LOOP
    IF session_user IN ('sethani','veerybird') THEN
      INSERT INTO vd_audit.events(actor,active_role,operation,object_type,schema_name,object_identity)
        VALUES(session_user,coalesce(nullif(current_setting('role'),'none'),session_user),item.command_tag,item.object_type,item.schema_name,item.object_identity);
    END IF;
    IF item.classid='pg_class'::regclass THEN PERFORM vd_audit.enroll_table(item.objid); END IF;
  END LOOP;
END $body$;
ALTER FUNCTION vd_audit.record_ddl() OWNER TO vd_audit_owner;
REVOKE ALL ON FUNCTION vd_audit.record_ddl() FROM PUBLIC;

CREATE OR REPLACE FUNCTION vd_audit.record_drop() RETURNS event_trigger
LANGUAGE plpgsql SECURITY DEFINER SET search_path = pg_catalog, vd_audit AS $body$
DECLARE item record;
BEGIN
  IF session_user IN ('sethani','veerybird') THEN
    FOR item IN SELECT * FROM pg_event_trigger_dropped_objects() LOOP
      INSERT INTO vd_audit.events(actor,active_role,operation,object_type,schema_name,object_identity)
        VALUES(session_user,coalesce(nullif(current_setting('role'),'none'),session_user),TG_TAG,item.object_type,item.schema_name,item.object_identity);
    END LOOP;
  END IF;
END $body$;
ALTER FUNCTION vd_audit.record_drop() OWNER TO vd_audit_owner;
REVOKE ALL ON FUNCTION vd_audit.record_drop() FROM PUBLIC;

DO $triggers$
DECLARE item record;
BEGIN
  FOR item IN SELECT c.oid FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace WHERE n.nspname='public' AND c.relkind IN ('r','p') LOOP
    PERFORM vd_audit.enroll_table(item.oid);
  END LOOP;
  IF NOT EXISTS (SELECT FROM pg_event_trigger WHERE evtname='vd_developer_ddl') THEN
    CREATE EVENT TRIGGER vd_developer_ddl ON ddl_command_end EXECUTE FUNCTION vd_audit.record_ddl();
  END IF;
  IF NOT EXISTS (SELECT FROM pg_event_trigger WHERE evtname='vd_developer_drop') THEN
    CREATE EVENT TRIGGER vd_developer_drop ON sql_drop EXECUTE FUNCTION vd_audit.record_drop();
  END IF;
END $triggers$;
COMMIT;
