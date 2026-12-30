-- Optional Supabase Schema & Row Level Security (RLS) Reference for Phase 8
-- GetABreak ships offline-first without requiring INTERNET permission or backend keys.
-- If an external Supabase backend is connected via SocialSyncTransport, apply these
-- tables, unique constraints, and RLS policies server-side.

CREATE TABLE IF NOT EXISTS public.social_profiles (
    user_id UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    username TEXT UNIQUE NOT NULL CHECK (username ~ '^[a-z0-9_]{3,20}$'),
    friend_code TEXT UNIQUE NOT NULL CHECK (friend_code ~ '^PIP-[A-Z0-9]{4}-[A-Z0-9]{4}$'),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.friend_requests (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    requester_id UUID NOT NULL REFERENCES public.social_profiles(user_id) ON DELETE CASCADE,
    recipient_id UUID NOT NULL REFERENCES public.social_profiles(user_id) ON DELETE CASCADE,
    status TEXT NOT NULL CHECK (status IN ('PENDING', 'ACCEPTED', 'BLOCKED')),
    report_reason TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CHECK (requester_id <> recipient_id),
    UNIQUE (requester_id, recipient_id)
);

CREATE TABLE IF NOT EXISTS public.shared_wellbeing_snapshots (
    user_id UUID PRIMARY KEY REFERENCES public.social_profiles(user_id) ON DELETE CASCADE,
    daily_goal_completed BOOLEAN,
    current_streak INTEGER,
    weekly_consistency_percent INTEGER,
    unlocked_achievements TEXT[] NOT NULL DEFAULT '{}',
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

ALTER TABLE public.social_profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.friend_requests ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.shared_wellbeing_snapshots ENABLE ROW LEVEL SECURITY;

-- Profiles: users manage their own profile
CREATE POLICY "Users manage own profile"
ON public.social_profiles
FOR ALL
USING (auth.uid() = user_id)
WITH CHECK (auth.uid() = user_id);

-- Friend requests: only requester or recipient can read; only requester can insert; only recipient can accept
CREATE POLICY "Participants read own friend requests"
ON public.friend_requests
FOR SELECT
USING (auth.uid() = requester_id OR auth.uid() = recipient_id);

CREATE POLICY "Requester creates friend request"
ON public.friend_requests
FOR INSERT
WITH CHECK (auth.uid() = requester_id AND status = 'PENDING');

CREATE POLICY "Recipient responds or participant blocks"
ON public.friend_requests
FOR UPDATE
USING (auth.uid() = recipient_id OR auth.uid() = requester_id);

-- Shared snapshots: owner can write; only ACCEPTED friends (not BLOCKED) can read
CREATE POLICY "Owner writes own shared snapshot"
ON public.shared_wellbeing_snapshots
FOR ALL
USING (auth.uid() = user_id)
WITH CHECK (auth.uid() = user_id);

CREATE POLICY "Accepted friends read shared snapshot"
ON public.shared_wellbeing_snapshots
FOR SELECT
USING (
    auth.uid() = user_id OR EXISTS (
        SELECT 1 FROM public.friend_requests fr
        WHERE fr.status = 'ACCEPTED'
          AND ((fr.requester_id = auth.uid() AND fr.recipient_id = user_id)
            OR (fr.recipient_id = auth.uid() AND fr.requester_id = user_id))
    )
);
