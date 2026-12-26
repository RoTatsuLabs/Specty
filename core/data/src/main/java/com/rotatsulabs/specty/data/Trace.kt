package com.rotatsulabs.specty.data

/** Lets the data layer write to the app's developer log. Nothing is built or recorded until the app sets [sink]. */
object Trace {
    @Volatile var sink: ((level: Char, tag: String, message: String, error: Throwable?) -> Unit)? = null

    inline fun d(tag: String, message: () -> String) {
        sink?.invoke('D', tag, message(), null)
    }

    inline fun w(tag: String, error: Throwable? = null, message: () -> String) {
        sink?.invoke('W', tag, message(), error)
    }
}
