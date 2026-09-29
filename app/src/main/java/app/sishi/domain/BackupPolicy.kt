package app.sishi.domain

fun automaticBackupDue(enabled: Boolean, revision: Long, savedRevision: Long, lastSuccess: Long, now: Long): Boolean =
    enabled && revision != savedRevision && (lastSuccess == 0L || now >= lastSuccess && now - lastSuccess >= 86_400_000L)
