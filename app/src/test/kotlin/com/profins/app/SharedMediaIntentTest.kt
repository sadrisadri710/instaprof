package com.profins.app

import android.content.Intent
import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class SharedMediaIntentTest {
    private fun send(vararg uris: String) = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
        type = "image/*"
        putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris.map(Uri::parse)))
    }

    @Test
    fun `only foreign content uris are accepted`() {
        val result = SharedMediaIntent.uris(
            send(
                "content://media/external/images/1",
                "file:///data/data/com.profins.app/files/datastore/session.preferences_pb",
                "content://com.profins.app.androidx-startup/x",
                "content://com.other.app.provider/photo.jpg",
            ),
            ownPackage = "com.profins.app",
        )
        assertEquals(
            listOf("content://media/external/images/1", "content://com.other.app.provider/photo.jpg"),
            result.map(Uri::toString),
        )
    }

    @Test
    fun `non media types are ignored`() {
        val intent = send("content://media/external/images/1").apply { type = "text/plain" }
        assertEquals(emptyList<Uri>(), SharedMediaIntent.uris(intent, "com.profins.app"))
    }
}
