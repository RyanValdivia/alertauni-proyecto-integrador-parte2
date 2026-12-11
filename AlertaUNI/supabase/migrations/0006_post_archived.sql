-- Anuncios archivados. El docente puede archivar/desarchivar un anuncio; los archivados salen del muro normal y se
-- consultan en la vista "Archivados". Migracion aditiva e idempotente.
alter table public.post add column if not exists archived boolean not null default false;
