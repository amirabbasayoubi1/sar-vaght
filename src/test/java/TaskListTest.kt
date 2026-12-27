package ir.sarvaght

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class TaskListTest {
    private fun task(due:Long,priority:String="") = JSONObject().put("due",due).put("priority",priority)

    @Test fun priorityBeforeTimeAndUnknownValuesLast() {
        val tasks=listOf(task(9,"بالا"),task(2,"پایین"),task(1),task(7,"بالا"),task(3,"متوسط"),task(4,"قدیمی"))
        assertEquals(listOf(7L,9L,3L,2L,1L,4L),tasks.byPriority().map { it.due })
    }

    @Test fun searchMatchesPersianArabicAndLatinDigits() {
        val item=task(1).put("title","قسط ۱۲").put("category","كاري")
        val tasks=listOf(item,task(2))
        for(q in listOf("  قسط  12 ","١٢","کاری"))assertEquals(listOf(item),tasks.matching(q))
        assertEquals(tasks,tasks.matching(" "))
        assertEquals(0,tasks.matching("درس").size)
    }

    @Test fun searchAcceptsSpacesForHalfSpacesAndKeepsOrder() {
        val items=listOf(task(1,"پایین"),task(2,"بالا")).onEach { it.put("category","رفت‌وآمد") }
        assertEquals(items,items.matching("رفت و آمد"))
    }
}
