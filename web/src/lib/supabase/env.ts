// Literal `process.env.NEXT_PUBLIC_*` accesses so Next.js inlines them at build time.
const url = process.env.NEXT_PUBLIC_SUPABASE_URL;
const anonKey = process.env.NEXT_PUBLIC_SUPABASE_ANON_KEY;

/**
 * Supabase project URL and anon (publishable) key. Read lazily, at request or click time, so
 * the build and tests work without them.
 */
export function supabaseEnv(): { url: string; anonKey: string } {
  if (!url || !anonKey) {
    throw new Error(
      "Supabase is not configured: set NEXT_PUBLIC_SUPABASE_URL and NEXT_PUBLIC_SUPABASE_ANON_KEY (see web/.env.example).",
    );
  }
  return { url, anonKey };
}
