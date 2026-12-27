package ir.sarvaght

import org.json.JSONObject as J

val taskCategories=listOf("شخصی","کاری","درس","خانه","خرید","قبض","درمان","ورزش","سایر")
val priorities=listOf("بالا","متوسط","پایین")
fun J.rank()=priorities.indexOf(s("priority")).let {if(it<0)priorities.size else it}

internal fun List<J>.byPriority() = sortedWith(compareBy<J> { it.rank() }.thenBy { it.due })

private fun String.searchKey() = latin().replace('ي','ی').replace('ك','ک')
    .filterNot { it.isWhitespace() || it == '\u200c' }

internal fun List<J>.matching(query:String):List<J> {
    val key=query.searchKey()
    if(key.isEmpty())return this
    return filter { it.s("title").searchKey().contains(key,true) || it.s("category").searchKey().contains(key,true) }
}
