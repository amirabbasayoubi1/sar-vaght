package ir.sarvaght

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], qualifiers="fa-rIR-w360dp-h800dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenTest {
    @get:Rule val ui = createAndroidComposeRule<Main>()
    @org.junit.After fun clearTestData() {
        ui.runOnIdle { Store(ui.activity).db.delete("records",null,null) }
    }

    private fun snapshot(name:String) {
        ui.waitForIdle()
        ui.runOnIdle {
            val view=ui.activity.window.decorView
            val image=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            view.draw(Canvas(image))
            val file=File("build/reports/screens/$name.png")
            file.parentFile?.mkdirs()
            file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG,100,it) }
        }
    }

    @Test fun tagsAndInstallmentSearch(){
        ui.onNodeWithText("کار جدید").performClick()
        ui.onAllNodes(hasSetTextAction()).onFirst().performTextInput("تماس با تیم")
        ui.onNodeWithText("دسته").performClick()
        ui.onNodeWithText("کاری").performClick()
        ui.onNodeWithText("اولویت").performClick()
        ui.onNodeWithText("بالا").performClick()
        ui.onNodeWithText("ذخیره").performScrollTo().performClick()
        ui.onNodeWithText("اولویت بالا").assertIsDisplayed()
        ui.onNodeWithText("کاری").assertIsDisplayed()
        snapshot("priority")
        ui.onNodeWithText("قسط‌ها (۰)").performClick()
        ui.onNodeWithText("تماس با تیم").assertDoesNotExist()
        ui.onNodeWithText("قسط جدید").performClick()
        ui.onAllNodes(hasSetTextAction())[0].performTextInput("وام ۲")
        ui.onAllNodes(hasSetTextAction())[1].performTextInput("۶")
        ui.onAllNodes(hasSetTextAction())[2].performTextInput("۰")
        ui.onAllNodes(hasSetTextAction())[3].performTextInput("۵۰۰۰۰۰")
        ui.onNodeWithText("ذخیره").performScrollTo().performClick()
        ui.onNodeWithText("وام ۲").assertIsDisplayed()
        snapshot("loanList")
        ui.onNodeWithText("تسک‌ها (۱)").performClick()
        ui.onNode(hasSetTextAction()).performTextInput("وام 2")
        ui.onNodeWithText("نتیجه‌ای پیدا نشد").assertDoesNotExist()
        ui.onNodeWithText("نمایش قسط‌ها").performClick()
        ui.onNodeWithText("وام ۲").assertIsDisplayed()
        ui.onNode(hasSetTextAction()).performTextReplacement("آزمایشی")
        ui.onNodeWithText("نتیجه‌ای پیدا نشد").assertIsDisplayed()
    }

    @Test fun navigateAndCreate() {
        snapshot("home")
        ui.onNodeWithText("کار جدید").performClick()
        ui.onAllNodes(hasSetTextAction()).onFirst().performTextInput("جلسه با تیم")
        ui.onNodeWithText("ذخیره").performScrollTo().performClick()
        ui.onNodeWithText("همه").performClick()
        ui.onNodeWithText("جلسه با تیم").assertIsDisplayed()
        snapshot("tasks")
        ui.onNodeWithText("تقویم").performClick()
        ui.onNodeWithText("بعدی").assertIsDisplayed()
        snapshot("calendar")
        ui.onNodeWithText("مالی").performClick()
        ui.onNodeWithText("خرج‌ها").assertIsDisplayed()
        snapshot("finance")
        ui.onNodeWithText("قسط جدید").performClick()
        ui.onNodeWithText("تعداد کل قسط‌ها").assertIsDisplayed()
        snapshot("loan")
        ui.onAllNodes(hasSetTextAction())[0].performTextInput("وام آزمایشی")
        ui.onAllNodes(hasSetTextAction())[1].performTextInput("۱۲")
        ui.onAllNodes(hasSetTextAction())[2].performTextInput("۳")
        ui.onAllNodes(hasSetTextAction())[3].performTextInput("۵۰۰۰۰۰")
        ui.onNodeWithText("ذخیره").performScrollTo().performClick()
        ui.onNodeWithText("ثبت پرداخت").performScrollTo().performClick()
        ui.onNodeWithText("تأیید").performClick()
        ui.onNodeWithText("۸ قسط مانده",substring=true).assertExists()
        snapshot("installment")
        ui.onNodeWithText("بیشتر").performClick()
        ui.onNodeWithText("نمایش و صدا").performClick()
        ui.onNodeWithText("تاریک").performClick()
        snapshot("settings")
        ui.runOnIdle {
            val store=Store(ui.activity)
            store.put("prefs",org.json.JSONObject().put("bank","TestBank"))
            store.receive("TestBank","برداشت ۷۰۰ ریال",now())
        }
        ui.onNodeWithText("مالی").performClick()
        ui.onNodeWithText("پیامک بانک",substring=true).performClick()
        ui.onNodeWithText("دسته‌بندی").performScrollTo().assertIsDisplayed()
        snapshot("bank")
        ui.onNodeWithText("دسته‌بندی").performClick()
        ui.onNodeWithText("خوراک").performClick()
        ui.onNodeWithText("برداشت بررسی‌نشده‌ای نیست.").assertExists()
    }
    @Test fun manualSenderFlow(){
        ui.onNodeWithText("مالی").performClick()
        ui.onNodeWithText("پیامک بانک").performClick()
        ui.onNodeWithText("افزودن").performClick()
        ui.onNode(hasSetTextAction()).performTextInput("۱۲۳۴۵")
        ui.onNodeWithText("ادامه").performClick()
        ui.onNode(hasSetTextAction()).performTextInput("بانک نمونه")
        ui.onNodeWithText("ذخیره").performClick()
        ui.onNodeWithText("بانک نمونه").assertIsDisplayed()
        ui.runOnIdle {
            val db=Store(ui.activity)
            org.junit.Assert.assertEquals("بانک نمونه",db.senderName("12345"))
            org.junit.Assert.assertTrue(db.pending().isEmpty())
        }
        snapshot("senders")
        ui.onNodeWithText("ویرایش").performClick()
        ui.onNodeWithText("حذف سرشماره").performClick()
        ui.onNodeWithText("تأیید").performClick()
        ui.onNodeWithText("بانک نمونه").assertDoesNotExist()
    }
}
