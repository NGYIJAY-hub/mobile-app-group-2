-- Read-only. Inspect locally before applying any migration.
select t.tgname, pg_get_triggerdef(t.oid) as trigger_definition,
       pg_get_functiondef(t.tgfoid) as function_definition
from pg_trigger t
where t.tgrelid = 'auth.users'::regclass and not t.tgisinternal
order by t.tgname;
