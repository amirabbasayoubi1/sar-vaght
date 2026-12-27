package ir.sarvaght

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class LedgerTest {
    @org.junit.After fun clearTestData() {
        Store(RuntimeEnvironment.getApplication()).db.delete("records",null,null)
    }
    private val store = Store(RuntimeEnvironment.getApplication())
    @Test fun withdrawalRequiresConfirmationAndUndoRestoresIt() {
        val time = now()
        store.put("prefs",JSONObject().put("bank","TestBank"))
        store.receive("Other","برداشت ۳۰۰ ریال",time)
        assertTrue(store.pending().isEmpty())
        repeat(2) { store.receive("TestBank","برداشت ۳۰۰ ریال",time) }
        val debit = store.pending().single()
        val task = JSONObject().put("title","آزمایشی").put("amount",300)
            .put("total",2).put("paid",1).put("due",time+600000).put("unit",3)
        store.save(task)
        assertEquals(1,store.get(task.id).optInt("paid"))
        repeat(2) { store.complete(task,debit.put("cat","قسط")) }
        assertEquals(1,store.all("h:").size)
        assertTrue(store.pending().isEmpty())
        assertEquals(0L,store.get(task.id).due)
        assertEquals(2,store.get(task.id).optInt("paid"))
        store.undo(store.get(task.id))
        assertEquals(1,store.get(task.id).optInt("paid"))
        assertEquals(task.due,store.get(task.id).due)
        assertEquals(debit.id,store.pending().single().id)
    }
}
