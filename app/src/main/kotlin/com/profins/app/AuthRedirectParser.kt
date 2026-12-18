package com.profins.app

import android.net.Uri
import com.profins.core.domain.model.AuthRedirect

/** profins://auth/callback?code=..&state=.. adresini çözer; başka adresler için null döner. */
object AuthRedirectParser {
    fun parse(uri: Uri?): AuthRedirect? {
        if (uri == null || uri.scheme != "profins" || uri.host != "auth" || uri.path != "/callback") return null
        return AuthRedirect(
            code = uri.getQueryParameter("code"),
            state = uri.getQueryParameter("state"),
            error = uri.getQueryParameter("error"),
        )
    }
}
