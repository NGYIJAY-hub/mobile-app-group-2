-- Disable public signup first. Removes only the registration additions.
begin;
drop trigger if exists zzzz_awasum_student_profile on auth.users;
drop trigger if exists awasum_student_gate on auth.users;
drop function if exists public.awasum_student_profile();
drop function if exists public.awasum_student_gate();
commit;
