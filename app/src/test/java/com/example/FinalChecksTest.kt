package com.example

import android.net.Uri
import androidx.room.Room
import com.example.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import okhttp3.*
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36])
class FinalChecksTest {
    private val context get()=RuntimeEnvironment.getApplication()
    private fun open()=Room.inMemoryDatabaseBuilder(context,MusicDatabase::class.java).build()

    @Test fun cleanPullPropagatesUnlikeAndKeepsPhoneFiles() = runBlocking {
        val a=open()
        val b=open()
        try {
            val song=testSongs.first()
            MusicRepository(context,a.musicDao()).rememberYouTube(song)
            a.musicDao().addFavorite(FavoriteTrackEntity(song.id))
            a.musicDao().upsertHistory(PlayHistoryEntity(song.id,2345,1,1234))
            b.musicDao().addFavorite(FavoriteTrackEntity("ms_1"))
            b.mergeLibrary(a.snapshot())
            assertEquals(1234L,b.musicDao().getHistoryEntry(song.id)?.lastPositionMs)
            assertEquals(listOf(song.id),b.musicDao().cloudLikes())
            a.musicDao().removeFavorite(song.id)
            b.mergeLibrary(a.snapshot(),replace=true)
            assertEquals(listOf("ms_1"),b.musicDao().observeFavoriteIds().first())
            assertEquals(a.snapshot().toString(),b.snapshot().toString())
        } finally { a.close();b.close() }
    }

    @Test fun recoveryRoundTripWithStubServer() = runBlocking {
        withTimeout(15000) {
            val db=open()
            val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
            val calls=java.util.Collections.synchronizedList(mutableListOf<String>())
            val client=OkHttpClient.Builder().addInterceptor { chain ->
                val req=chain.request()
                val path=req.url.encodedPath
                val content=JSONObject(Buffer().also { req.body!!.writeTo(it) }.readUtf8())
                val reply=when(path) {
                    "/auth/v1/recover" -> {
                        assertEquals("com.tometo.music://login",req.url.queryParameter("redirect_to"))
                        assertEquals("s256",content.getString("code_challenge_method"))
                        "{}"
                    }
                    "/auth/v1/token" -> {
                        assertEquals("pkce",req.url.queryParameter("grant_type"))
                        assertEquals("example",content.getString("auth_code"))
                        assertTrue(content.getString("code_verifier").length>=43)
                        """{"access_token":"test-recovery-token"}"""
                    }
                    "/auth/v1/user" -> {
                        assertEquals("PUT",req.method)
                        assertEquals("Bearer test-recovery-token",req.header("Authorization"))
                        assertEquals("example-only",content.getString("password"))
                        "{}"
                    }
                    else -> error("Unexpected path")
                }
                calls.add(path)
                Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                    .body(reply.toResponseBody()).build()
            }.build()
            try {
                val cloud=CloudAccount(context,db,scope,MutableStateFlow(false),client=client)
                cloud.authenticate("test@example.org","","recover")
                while(calls.size<1 || cloud.busy) delay(20)
                cloud.finishLogin(Uri.parse("com.tometo.music://login?code=example"))
                while(calls.size<2 || cloud.busy) delay(20)
                assertTrue(cloud.recovering)
                cloud.resetPassword("example-only")
                while(calls.size<3 || cloud.busy) delay(20)
                assertFalse(cloud.recovering)
                assertTrue(cloud.needsLogin)
                assertTrue(cloud.status.contains("updated"))
            } finally { scope.cancel();db.close() }
        }
    }
}
