package `in`.voxagent.mobile

/** Custom installations without Supabase still use the original mobile API. */
internal val usesCore =
    BuildConfig.VOX_SUPABASE_URL.isNotBlank() && BuildConfig.VOX_SUPABASE_ANON_KEY.isNotBlank()
