package com.deeli.ai

import android.content.Context

/** Keep the encrypted legacy conversations intact. They remain separate from
 * the new local session. Never open them implicitly on a shared phone. */
object Migration {
    fun run(c:Context){
        if(c.flag("local_v1"))return
        val accounts=c.getSharedPreferences("deeli_accounts",0)
        val old=c.getSharedPreferences("deeli_ai_prefs",0)
        val edit=old.edit()
        for(name in old.all.keys){
            if(!name.matches(Regex("acct_[a-f0-9]{16}_(history|reminders)")))edit.remove(name)
        }
        val profile=AppPrefs.get(c)?:return
        val p=profile.edit().remove("custom_base_url").remove("custom_model").remove("continuous_mode")
        if(!profile.contains("english"))p.putBoolean("english",c.pref("language").equals("English",true))
        if(c.pref("user_name").isBlank()){
            val id=accounts.getString("session_email",null)
            p.putString("user_name",accounts.getString("name_$id","Adeel").orEmpty().ifBlank{"Adeel"})
        }
        p.apply()
        edit.apply()
        accounts.edit().clear().apply()
        AppPrefs.putBool(c,"local_v1",true)
    }
}
