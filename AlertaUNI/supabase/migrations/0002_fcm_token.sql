-- Token FCM del dispositivo, para que el backend pueda dirigir pushes a un usuario.
alter table public.profile add column if not exists fcm_token text;
