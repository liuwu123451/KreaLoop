package com.krealoop.loopsmith.data.network

/**
 * Login method (`ymachouruxm`).
 *
 * The interface document does not give the meaning of the enumeration, only stating that 3/4/5/6 is obsolete; test server `/kwrikobwdgb`
 * The returned login method list is `[1, 0, 7]`, which is processed according to the client's habits as 0=email, 1=Google, 7=visitor.
 * The design draft requires not to be made by Apple, so 2 is not provided here.
 */
object LoginType {
    /** Email + Password */
    const val EMAIL = 0L

    /** Google (requires Web Client ID/ID Token, currently only placeholder) */
    const val GOOGLE = 1L

    /** Visitor (anonymous) */
    const val GUEST = 7L
}