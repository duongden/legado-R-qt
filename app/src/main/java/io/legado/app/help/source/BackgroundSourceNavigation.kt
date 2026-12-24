package io.legado.app.help.source

import kotlin.coroutines.CoroutineContext

/** Identifies source rules running for shelf refresh or reader prefetch. */
internal object BackgroundSourceNavigation : CoroutineContext.Element,
    CoroutineContext.Key<BackgroundSourceNavigation> {
    override val key: CoroutineContext.Key<*> get() = this
}
