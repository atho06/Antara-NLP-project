-- Antara Cloud Database Schema (Supabase / PostgreSQL)
-- Run this once in your Supabase Dashboard -> SQL Editor -> New Query.

CREATE TABLE IF NOT EXISTS public.antara_users (
    id BIGSERIAL PRIMARY KEY,
    email TEXT UNIQUE NOT NULL,
    password_hash TEXT NOT NULL,
    full_name TEXT DEFAULT 'Friend',
    phone TEXT DEFAULT '',
    trusted_contact_name TEXT DEFAULT '',
    trusted_contact_phone TEXT DEFAULT '',
    trusted_contact_email TEXT DEFAULT '',
    menstrual_phase TEXT DEFAULT 'not_tracking',
    streak_count INTEGER DEFAULT 0,
    last_streak_date TEXT DEFAULT '',
    created_at TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.antara_sessions (
    id BIGSERIAL PRIMARY KEY,
    remote_id TEXT UNIQUE NOT NULL,
    user_email TEXT NOT NULL REFERENCES public.antara_users(email) ON DELETE CASCADE,
    duration_minutes INTEGER DEFAULT 5,
    category TEXT DEFAULT 'daily_routine',
    dominant_emotion TEXT DEFAULT 'calm_grounded',
    emotions_log TEXT DEFAULT '',
    summary TEXT DEFAULT '',
    exchanges_count INTEGER DEFAULT 0,
    completed_at TEXT NOT NULL,
    created_at TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.antara_session_messages (
    id BIGSERIAL PRIMARY KEY,
    session_remote_id TEXT NOT NULL REFERENCES public.antara_sessions(remote_id) ON DELETE CASCADE,
    user_email TEXT NOT NULL,
    message_order INTEGER NOT NULL,
    sender TEXT NOT NULL,
    message_text TEXT NOT NULL,
    emotion TEXT DEFAULT '',
    is_crisis BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.antara_feedback (
    id BIGSERIAL PRIMARY KEY,
    user_email TEXT DEFAULT '',
    user_name TEXT DEFAULT 'Anonymous',
    category TEXT DEFAULT 'General experience',
    rating INTEGER DEFAULT 5,
    feedback_text TEXT NOT NULL,
    app_version TEXT DEFAULT '',
    created_at TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.antara_app_installs (
    id BIGSERIAL PRIMARY KEY,
    install_id TEXT UNIQUE NOT NULL,
    device_model TEXT DEFAULT '',
    android_version TEXT DEFAULT '',
    app_version TEXT DEFAULT '',
    installed_at TIMESTAMPTZ DEFAULT NOW(),
    last_seen_at TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_antara_sessions_email ON public.antara_sessions(user_email);
CREATE INDEX IF NOT EXISTS idx_antara_messages_session ON public.antara_session_messages(session_remote_id);

-- Disable RLS for simple project-key access (or add custom policies for production)
ALTER TABLE public.antara_users DISABLE ROW LEVEL SECURITY;
ALTER TABLE public.antara_sessions DISABLE ROW LEVEL SECURITY;
ALTER TABLE public.antara_session_messages DISABLE ROW LEVEL SECURITY;
ALTER TABLE public.antara_feedback DISABLE ROW LEVEL SECURITY;
ALTER TABLE public.antara_app_installs DISABLE ROW LEVEL SECURITY;

GRANT USAGE ON SCHEMA public TO anon, authenticated;
GRANT ALL ON TABLE public.antara_users, public.antara_sessions, public.antara_session_messages, public.antara_feedback, public.antara_app_installs TO anon, authenticated;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO anon, authenticated;

NOTIFY pgrst, 'reload schema';
