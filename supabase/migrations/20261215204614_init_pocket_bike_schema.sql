-- 1. Tabela Rowerów (Ekran: GARAŻ i DODAJ ROWER)
create table public.bikes (
  id uuid default gen_random_uuid() primary key,
  user_id uuid references auth.users on delete cascade not null default auth.uid(),
  custom_name text not null,
  brand text not null,
  model text not null,
  production_year int,
  frame_size text,
  wheel_size text,
  frame_number text,
  photo_path text,
  created_at timestamptz default now() not null
);

-- 2. Tabela Napraw (Ekran: Szczegóły roweru -> Naprawy i DODAJ NAPRAWĘ)
create table public.repairs (
  id uuid default gen_random_uuid() primary key,
  bike_id uuid references public.bikes on delete cascade not null,
  user_id uuid references auth.users on delete cascade not null default auth.uid(),
  service_name text not null,
  repair_date date not null,
  description text,
  created_at timestamptz default now() not null
);

-- 3. Tabela Faktur (Ekran: FAKTURY i DODAJ FAKTURĘ)
create table public.invoices (
  id uuid default gen_random_uuid() primary key,
  bike_id uuid references public.bikes on delete cascade not null,
  user_id uuid references auth.users on delete cascade not null default auth.uid(),
  title text not null,
  issue_date date not null,
  invoice_number text not null,
  pdf_path text not null,
  created_at timestamptz default now() not null
);

-- Włączenie zabezpieczeń Row Level Security (RLS)
alter table public.bikes enable row level security;
alter table public.repairs enable row level security;
alter table public.invoices enable row level security;

create policy "Users manage own bikes" on public.bikes
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

create policy "Users manage own repairs" on public.repairs
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

create policy "Users manage own invoices" on public.invoices
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

-- 4. Prywatne zasobniki Storage na zdjęcia rowerów oraz PDF-y faktur
insert into storage.buckets (id, name, public)
values
  ('bike-photos', 'bike-photos', false),
  ('invoices-pdf', 'invoices-pdf', false)
on conflict (id) do nothing;

create policy "Users manage own storage files" on storage.objects
  for all using (
    bucket_id in ('bike-photos', 'invoices-pdf')
    and (storage.foldername(name))[1] = auth.uid()::text
  )
  with check (
    bucket_id in ('bike-photos', 'invoices-pdf')
    and (storage.foldername(name))[1] = auth.uid()::text
  );