package ir.sarvaght

import android.content.*
import android.database.MatrixCursor
import android.net.Uri
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class InboxTest {
    @org.junit.After fun clearTestData() {
        Store(RuntimeEnvironment.getApplication()).db.delete("records",null,null)
    }
    @Test fun onlySelectedBankIsImportedOnce() = runBlocking {
        val store=Store(RuntimeEnvironment.getApplication())
        store.put("prefs",JSONObject().put("bank","BankA،BankB"))
        val stamp=now()
        val provider=object:ContentProvider(){
            override fun onCreate()=true
            override fun getType(uri:Uri):String?=null
            override fun insert(uri:Uri,values:ContentValues?):Uri?=null
            override fun delete(uri:Uri,s:String?,a:Array<out String>?)=0
            override fun update(uri:Uri,v:ContentValues?,s:String?,a:Array<out String>?)=0
            override fun query(uri:Uri,p:Array<out String>?,s:String?,a:Array<out String>?,sort:String?):MatrixCursor {
                assertEquals("BankA",a!![0])
                return MatrixCursor(arrayOf("address","body","date","date_sent")).apply {
                    addRow(arrayOf<Any>("BankB","برداشت ۲۰۰ ریال",stamp,0))
                    addRow(arrayOf<Any>("BankA","رمز برداشت 123456",stamp,0))
                    addRow(arrayOf<Any>("BankA","برداشت ۲۰۰ تومان",stamp,0))
                    addRow(arrayOf<Any>("BankA","برداشت ۲۰۰ تومان",stamp-1000,0))
                }
            }
        }
        provider.attachInfo(store.c,android.content.pm.ProviderInfo().apply { authority="sms" })
        ShadowContentResolver.registerProviderInternal("sms",provider)
        assertEquals(1,store.readInbox(listOf("BankA")))
        assertEquals(0,store.readInbox(listOf("BankA")))
        val row=store.pending().single()
        assertEquals("BankA",row.s("sender"))
        assertEquals(2000L,row.optLong("amount"))
        assertFalse(row.toString().contains("برداشت"))
    }
}
