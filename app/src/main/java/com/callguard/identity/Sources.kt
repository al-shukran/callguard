package com.callguard.identity

import com.callguard.core.PhoneNumber
import com.callguard.data.BundledDatabase
import com.callguard.data.CacheRepository
import com.callguard.prefs.Settings
import kotlinx.coroutines.flow.StateFlow

internal const val APP_ORIGIN_PREFIX = "app:"

/** Cache origin of a carrier (CNAP) name that versions up to 0.2.0 stored after a call. */
internal const val CNAP_ORIGIN = "call"

/** Name delivered by the network with the call. */
class CnapSource : LookupSource {
    override val kind = SourceKind.CNAP

    override fun isAvailable() = true

    override fun lookup(
        n: PhoneNumber,
        ctx: LookupContext,
    ) = ctx.cnapName
}

/** No operator API is wired up, so it is never available. */
class OperatorServiceSource : LookupSource {
    override val kind = SourceKind.OPERATOR_SERVICE

    override fun isAvailable() = false

    override fun lookup(
        n: PhoneNumber,
        ctx: LookupContext,
    ): String? = null
}

/**
 * Names learned from a messaging app; only used while the bridge is enabled for that app and [isGenuine] confirms the
 * installed app is signed by its own key, so a name stored while another app held that package name is not shown.
 */
class AppProfileSource(
    private val cache: CacheRepository,
    private val settings: StateFlow<Settings>,
    private val isGenuine: (String) -> Boolean,
) : LookupSource {
    override val kind = SourceKind.APP_PROFILE

    override fun isAvailable() = true

    override fun lookup(
        n: PhoneNumber,
        ctx: LookupContext,
    ): String? {
        val entry = cache.get(n) ?: return null
        if (!entry.origin.startsWith(APP_ORIGIN_PREFIX)) return null
        val pkg = entry.origin.removePrefix(APP_ORIGIN_PREFIX)
        val enabled = settings.value.bridgeApps[pkg] == true
        return if (enabled && isGenuine(pkg)) entry.name else null
    }
}

/**
 * Names learned from messages. App-origin entries are read only by [AppProfileSource]. A [CNAP_ORIGIN] entry is never
 * read: the caller's carrier sets that name, so it names nobody once the call is over.
 */
class CacheSource(
    private val cache: CacheRepository,
) : LookupSource {
    override val kind = SourceKind.ON_DEVICE_CACHE

    override fun isAvailable() = true

    override fun lookup(
        n: PhoneNumber,
        ctx: LookupContext,
    ): String? = cache.get(n)?.takeUnless { it.origin.startsWith(APP_ORIGIN_PREFIX) || it.origin == CNAP_ORIGIN }?.name
}

class BundledSource(
    private val bundled: BundledDatabase,
) : LookupSource {
    override val kind = SourceKind.BUNDLED_DATABASE

    override fun isAvailable() = true

    override fun lookup(
        n: PhoneNumber,
        ctx: LookupContext,
    ): String? = bundled.nameFor(n)
}

/** Opt-in remote lookup. There is no backend yet, so it never returns a name. */
class OnlineLookupSource(
    private val settings: StateFlow<Settings>,
) : LookupSource {
    override val kind = SourceKind.ONLINE_LOOKUP

    override fun isAvailable() = settings.value.onlineLookup

    override fun lookup(
        n: PhoneNumber,
        ctx: LookupContext,
    ): String? = null
}
