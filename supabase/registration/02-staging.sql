-- Staging only. First check the existing profile/role provisioning trigger.
-- This affects ALL new auth accounts, including invitations and dashboard creation.
begin;
create function public.awasum_student_gate() returns trigger
language plpgsql security invoker set search_path = ''
as $$
begin
    if tg_op = 'UPDATE' then
        if new.email is not distinct from old.email then return new; end if;
    end if;
    if new.email is null or lower(new.email) !~ '^[a-z0-9_+-][a-z0-9._+-]{0,63}@siswa[.]um[.]edu[.]my$'
       or position('..' in new.email) > 0 or position('.@' in new.email) > 0 then
        raise exception 'A UM student email is required';
    end if;
    if tg_op = 'INSERT' then
        if coalesce(length(btrim(new.raw_user_meta_data ->> 'full_name')),0) not between 1 and 100
           or coalesce(length(btrim(new.raw_user_meta_data ->> 'faculty')),0) not between 1 and 100 then
            raise exception 'Name and faculty are required';
        end if;
        new.raw_user_meta_data := jsonb_build_object(
            'full_name', btrim(new.raw_user_meta_data ->> 'full_name'),
            'faculty', btrim(new.raw_user_meta_data ->> 'faculty'));
    end if;
    return new;
end;
$$;
revoke all on function public.awasum_student_gate() from public, anon, authenticated;
create trigger awasum_student_gate before insert or update of email on auth.users
for each row execute function public.awasum_student_gate();

-- Runs after the project's existing AFTER INSERT trigger, in trigger-name order.
-- Fail closed if the normal user role or profile was not provisioned.
create function public.awasum_student_profile() returns trigger
language plpgsql security definer set search_path = ''
as $$
begin
    if not exists (select 1 from public.user_roles where user_id=new.id and role='user')
       or exists (select 1 from public.user_roles where user_id=new.id and role is distinct from 'user') then
        raise exception 'Student role provisioning failed';
    end if;
    update public.profiles set full_name = new.raw_user_meta_data ->> 'full_name',
        faculty = new.raw_user_meta_data ->> 'faculty' where id = new.id;
    if not found then raise exception 'Student profile provisioning failed'; end if;
    return new;
end;
$$;
revoke all on function public.awasum_student_profile() from public, anon, authenticated;
create trigger zzzz_awasum_student_profile after insert on auth.users
for each row execute function public.awasum_student_profile();
commit;
