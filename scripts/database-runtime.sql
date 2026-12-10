-- Operator-only: retain shared application ownership without bootstrap ownership.
SET ROLE NONE;
SET log_statement='none';
SET log_min_error_statement='panic';
SET log_parameter_max_length=0;
SET log_parameter_max_length_on_error=0;
BEGIN;
DO $runtime$
DECLARE verifier text;
BEGIN
  IF current_database()<>'vampiredatabase' OR NOT (SELECT rolsuper FROM pg_roles WHERE rolname=current_user) THEN
    RAISE EXCEPTION 'Requires application database and emergency administrator';
  END IF;
  IF EXISTS(SELECT FROM pg_roles WHERE rolname='vd_runtime') THEN
    IF (SELECT shobj_description(oid,'pg_authid') FROM pg_roles WHERE rolname='vd_runtime') IS DISTINCT FROM 'Vampire Database runtime hardening' THEN
      RAISE EXCEPTION 'Unmanaged runtime role exists';
    END IF;
  ELSE
    SELECT rolpassword INTO STRICT verifier FROM pg_authid WHERE rolname='vampire';
    IF verifier IS NULL OR verifier NOT LIKE 'SCRAM-SHA-256$%' THEN
      RAISE EXCEPTION 'Expected existing SCRAM credential';
    END IF;
    EXECUTE format('CREATE ROLE vd_runtime LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION NOBYPASSRLS PASSWORD %L',verifier);
    COMMENT ON ROLE vd_runtime IS 'Vampire Database runtime hardening';
  END IF;
END $runtime$;
ALTER ROLE vd_runtime LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION NOBYPASSRLS;
GRANT vd_app_admin TO vd_runtime WITH ADMIN FALSE;
ALTER ROLE vd_runtime IN DATABASE vampiredatabase SET role='vd_app_admin';
ALTER ROLE vd_runtime SET log_statement='none';
ALTER ROLE vd_runtime SET log_min_error_statement='panic';
ALTER ROLE vd_runtime SET log_parameter_max_length=0;
ALTER ROLE vd_runtime SET log_parameter_max_length_on_error=0;
COMMIT;
