/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package config

object BuildTimeConfig {
    const val APPLICATION_ID = "com.freewaychat.android"
    const val APPLICATION_NAME = "Freeway"
    val METADATA_HOST_REVERSED: String? = "com.freewaychat.android"
    val OAUTH_CLIENT_URL_PATH: String? = null
    val URL_WEBSITE: String? = "https://freewaychat.com"
    val URL_LOGO: String? = "https://freewaychat.com/icon.png"
    val URL_COPYRIGHT: String? = "https://freewaychat.com/copyright"
    val URL_ACCEPTABLE_USE: String? = "https://freewaychat.com/terms"
    val URL_PRIVACY: String? = "https://freewaychat.com/privacy"
    val URL_POLICY: String? = "https://freewaychat.com/privacy"
    val SERVICES_MAPTILER_BASE_URL: String? = null
    val SERVICES_MAPTILER_APIKEY: String? = null
    val SERVICES_MAPTILER_LIGHT_MAPID: String? = null
    val SERVICES_MAPTILER_DARK_MAPID: String? = null
    val SERVICES_POSTHOG_HOST: String? = null
    val SERVICES_POSTHOG_APIKEY: String? = null
    val SERVICES_SENTRY_DSN: String? = null
    val SERVICES_SENTRY_DSN_RUST: String? = null
    val BUG_REPORT_URL: String? = null
    val BUG_REPORT_APP_NAME: String? = null
    const val PUSH_CONFIG_INCLUDE_FIREBASE: Boolean = true
    const val PUSH_CONFIG_INCLUDE_UNIFIED_PUSH: Boolean = true
    val PUSHER_APP_ID_RELEASE: String? = "com.freewaychat.android"
    val PUSHER_APP_ID_DEBUG: String? = "com.freewaychat.android.dev"
    val PUSHER_APP_ID_NIGHTLY: String? = "com.freewaychat.android.dev"
    const val ELEMENT_LINKS_ENABLED: Boolean = true
    const val ELEMENT_MOBILE_LINK_PATH: String = "/element/"
}
