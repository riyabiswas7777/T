package ayx.whatsapp

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import java.util.Locale

/**
 * App language (Raju order 2026-12-22: Russian, Indonesian, Polish,
 * sab important; backend install data 167: Russian 44, English 68,
 * Spanish 16, Arabic 7, Indonesian 6, Polish 4, German 3, Persian 3,
 * Portuguese/French/Italian/Romanian/Chinese 2-2, Hindi/Bengali/
 * Turkish/Urdu bhi). Pehli baar device locale se khud choose hota
 * hai, Settings me Appearance ke niche Language row ke andar
 * left/right button se badal sakte hain.
 * "WhatsAyX" naam kabhi translate nahi hota.
 * Har UI text Lang.t("English text") / Lang.f("... %s ...", arg) se
 * jata hai (Raju order 2026-12-22: har ek text, kuch missing nahi).
 * Poori string table LangStrings.kt me hai, English text hi key hai.
 */
object Lang {
    val code = mutableStateOf("en")
    private var prefs: android.content.SharedPreferences? = null

    // code -> apni bhasha me naam (picker me yahi dikhta hai)
    val languages: List<Pair<String, String>> = listOf(
        "en" to "English",
        "ru" to "Русский",
        "es" to "Español",
        "id" to "Bahasa Indonesia",
        "ar" to "العربية",
        "pl" to "Polski",
        "de" to "Deutsch",
        "fa" to "فارسی",
        "pt" to "Português",
        "hi" to "हिन्दी",
        "ur" to "اردو",
        "bn" to "বাংলা",
        "tr" to "Türkçe",
        "fr" to "Français",
        "it" to "Italiano",
        "zh" to "中文",
        "ro" to "Română",
        "nl" to "Nederlands",
    )

    fun init(ctx: Context) {
        if (prefs != null) return
        prefs = ctx.getSharedPreferences("ayxlang", Context.MODE_PRIVATE)
        val saved = prefs!!.getString("code", null)
        code.value = if (saved != null && languages.any { it.first == saved }) saved
        else {
            val dev = Locale.getDefault().language.lowercase(Locale.US)
            if (languages.any { it.first == dev }) dev else "en"
        }
    }

    fun set(c: String) {
        if (languages.none { it.first == c }) return
        code.value = c
        prefs?.edit()?.putString("code", c)?.apply()
    }

    fun t(key: String): String {
        if (code.value == "en") return TABLES["en"]!![key] ?: key
        val table = TABLES[code.value]
        if (table != null) table[key]?.let { return it }
        LangStrings.STRINGS[code.value]?.get(key)?.let { return it }
        return TABLES["en"]!![key] ?: key
    }

    /** Template wala text: Lang.f("%s sent, %s failed", a, b).
     * Translation me %s ki jagah badal sakti hai, ginti wahi rahegi. */
    fun f(template: String, vararg args: Any?): String {
        var out = t(template)
        for (a in args) {
            val idx = out.indexOf("%s")
            if (idx < 0) break
            out = out.substring(0, idx) + a.toString() + out.substring(idx + 2)
        }
        return out
    }

    private fun table(vararg pairs: Pair<String, String>) = mapOf(*pairs)

    private val TABLES: Map<String, Map<String, String>> = mapOf(
        "en" to table(
            "home" to "Home", "status" to "Status", "settings" to "Settings",
            "chats" to "Chats", "groups" to "Groups", "community" to "Community",
            "search" to "Search", "message" to "Message", "appearance" to "Appearance",
            "language" to "Language", "normal" to "Normal", "glass" to "Glass",
            "style" to "Style", "lookFeel" to "Look & feel", "effects" to "Effects",
            "longPress" to "Long press", "motionBlur" to "Motion blur", "text" to "Text",
            "fontEmoji" to "Font & Emoji", "profile" to "Profile", "about" to "About",
            "support" to "Support", "feedback" to "Feedback", "sync" to "Sync",
            "broadcast" to "Broadcast", "chat" to "Chat", "notifications" to "Notifications",
            "privacy" to "Privacy", "storage" to "Storage", "help" to "Help",
            "cancel" to "Cancel", "ok" to "OK", "save" to "Save", "delete" to "Delete",
            "edit" to "Edit", "send" to "Send", "online" to "online", "typing" to "typing…",
            "myStatus" to "My Status", "updates" to "Updates", "calls" to "Calls",
            "archived" to "Archived", "blocked" to "Blocked", "wallpaper" to "Wallpaper",
            "theme" to "Theme",
        ),
        "ru" to table(
            "home" to "Главная", "status" to "Статус", "settings" to "Настройки",
            "chats" to "Чаты", "groups" to "Группы", "community" to "Сообщества",
            "search" to "Поиск", "message" to "Сообщение", "appearance" to "Оформление",
            "language" to "Язык", "normal" to "Обычный", "glass" to "Стекло",
            "style" to "Стиль", "lookFeel" to "Внешний вид", "effects" to "Эффекты",
            "longPress" to "Долгое нажатие", "motionBlur" to "Размытие в движении", "text" to "Текст",
            "fontEmoji" to "Шрифт и эмодзи", "profile" to "Профиль", "about" to "О приложении",
            "support" to "Поддержка", "feedback" to "Отзыв", "sync" to "Синхронизация",
            "broadcast" to "Рассылка", "chat" to "Чат", "notifications" to "Уведомления",
            "privacy" to "Конфиденциальность", "storage" to "Хранилище", "help" to "Помощь",
            "cancel" to "Отмена", "ok" to "OK", "save" to "Сохранить", "delete" to "Удалить",
            "edit" to "Изменить", "send" to "Отправить", "online" to "в сети", "typing" to "печатает…",
            "myStatus" to "Мой статус", "updates" to "Обновления", "calls" to "Звонки",
            "archived" to "Архив", "blocked" to "Заблокированные", "wallpaper" to "Обои",
            "theme" to "Тема",
        ),
        "es" to table(
            "home" to "Inicio", "status" to "Estado", "settings" to "Ajustes",
            "chats" to "Chats", "groups" to "Grupos", "community" to "Comunidades",
            "search" to "Buscar", "message" to "Mensaje", "appearance" to "Apariencia",
            "language" to "Idioma", "normal" to "Normal", "glass" to "Cristal",
            "style" to "Estilo", "lookFeel" to "Aspecto", "effects" to "Efectos",
            "longPress" to "Pulsación larga", "motionBlur" to "Desenfoque de movimiento", "text" to "Texto",
            "fontEmoji" to "Fuente y emoji", "profile" to "Perfil", "about" to "Acerca de",
            "support" to "Soporte", "feedback" to "Comentarios", "sync" to "Sincronizar",
            "broadcast" to "Difusión", "chat" to "Chat", "notifications" to "Notificaciones",
            "privacy" to "Privacidad", "storage" to "Almacenamiento", "help" to "Ayuda",
            "cancel" to "Cancelar", "ok" to "OK", "save" to "Guardar", "delete" to "Eliminar",
            "edit" to "Editar", "send" to "Enviar", "online" to "en línea", "typing" to "escribiendo…",
            "myStatus" to "Mi estado", "updates" to "Novedades", "calls" to "Llamadas",
            "archived" to "Archivados", "blocked" to "Bloqueados", "wallpaper" to "Fondo de pantalla",
            "theme" to "Tema",
        ),
        "id" to table(
            "home" to "Beranda", "status" to "Status", "settings" to "Pengaturan",
            "chats" to "Chat", "groups" to "Grup", "community" to "Komunitas",
            "search" to "Cari", "message" to "Pesan", "appearance" to "Tampilan",
            "language" to "Bahasa", "normal" to "Normal", "glass" to "Kaca",
            "style" to "Gaya", "lookFeel" to "Tampilan & nuansa", "effects" to "Efek",
            "longPress" to "Tekan lama", "motionBlur" to "Blur gerakan", "text" to "Teks",
            "fontEmoji" to "Font & Emoji", "profile" to "Profil", "about" to "Tentang",
            "support" to "Dukungan", "feedback" to "Masukan", "sync" to "Sinkron",
            "broadcast" to "Siaran", "chat" to "Chat", "notifications" to "Notifikasi",
            "privacy" to "Privasi", "storage" to "Penyimpanan", "help" to "Bantuan",
            "cancel" to "Batal", "ok" to "OK", "save" to "Simpan", "delete" to "Hapus",
            "edit" to "Edit", "send" to "Kirim", "online" to "online", "typing" to "mengetik…",
            "myStatus" to "Status saya", "updates" to "Pembaruan", "calls" to "Panggilan",
            "archived" to "Diarsipkan", "blocked" to "Diblokir", "wallpaper" to "Wallpaper",
            "theme" to "Tema",
        ),
        "ar" to table(
            "home" to "الرئيسية", "status" to "الحالة", "settings" to "الإعدادات",
            "chats" to "الدردشات", "groups" to "المجموعات", "community" to "المجتمعات",
            "search" to "بحث", "message" to "رسالة", "appearance" to "المظهر",
            "language" to "اللغة", "normal" to "عادي", "glass" to "زجاجي",
            "style" to "النمط", "lookFeel" to "المظهر والإحساس", "effects" to "التأثيرات",
            "longPress" to "الضغط المطول", "motionBlur" to "تمويه الحركة", "text" to "النص",
            "fontEmoji" to "الخط والإيموجي", "profile" to "الملف الشخصي", "about" to "حول",
            "support" to "الدعم", "feedback" to "الملاحظات", "sync" to "المزامنة",
            "broadcast" to "البث", "chat" to "دردشة", "notifications" to "الإشعارات",
            "privacy" to "الخصوصية", "storage" to "التخزين", "help" to "المساعدة",
            "cancel" to "إلغاء", "ok" to "حسناً", "save" to "حفظ", "delete" to "حذف",
            "edit" to "تعديل", "send" to "إرسال", "online" to "متصل", "typing" to "يكتب…",
            "myStatus" to "حالتي", "updates" to "التحديثات", "calls" to "المكالمات",
            "archived" to "المؤرشفة", "blocked" to "المحظورون", "wallpaper" to "الخلفية",
            "theme" to "السمة",
        ),
        "pl" to table(
            "home" to "Główna", "status" to "Status", "settings" to "Ustawienia",
            "chats" to "Czaty", "groups" to "Grupy", "community" to "Społeczności",
            "search" to "Szukaj", "message" to "Wiadomość", "appearance" to "Wygląd",
            "language" to "Język", "normal" to "Normalny", "glass" to "Szkło",
            "style" to "Styl", "lookFeel" to "Wygląd i styl", "effects" to "Efekty",
            "longPress" to "Długie naciśnięcie", "motionBlur" to "Rozmycie ruchu", "text" to "Tekst",
            "fontEmoji" to "Czcionka i emoji", "profile" to "Profil", "about" to "Informacje",
            "support" to "Wsparcie", "feedback" to "Opinia", "sync" to "Synchronizacja",
            "broadcast" to "Transmisja", "chat" to "Czat", "notifications" to "Powiadomienia",
            "privacy" to "Prywatność", "storage" to "Pamięć", "help" to "Pomoc",
            "cancel" to "Anuluj", "ok" to "OK", "save" to "Zapisz", "delete" to "Usuń",
            "edit" to "Edytuj", "send" to "Wyślij", "online" to "online", "typing" to "pisze…",
            "myStatus" to "Mój status", "updates" to "Aktualności", "calls" to "Połączenia",
            "archived" to "Archiwum", "blocked" to "Zablokowani", "wallpaper" to "Tapeta",
            "theme" to "Motyw",
        ),
        "de" to table(
            "home" to "Start", "status" to "Status", "settings" to "Einstellungen",
            "chats" to "Chats", "groups" to "Gruppen", "community" to "Communitys",
            "search" to "Suchen", "message" to "Nachricht", "appearance" to "Darstellung",
            "language" to "Sprache", "normal" to "Normal", "glass" to "Glas",
            "style" to "Stil", "lookFeel" to "Aussehen", "effects" to "Effekte",
            "longPress" to "Langes Drücken", "motionBlur" to "Bewegungsunschärfe", "text" to "Text",
            "fontEmoji" to "Schrift & Emoji", "profile" to "Profil", "about" to "Über",
            "support" to "Support", "feedback" to "Feedback", "sync" to "Synchronisieren",
            "broadcast" to "Broadcast", "chat" to "Chat", "notifications" to "Benachrichtigungen",
            "privacy" to "Datenschutz", "storage" to "Speicher", "help" to "Hilfe",
            "cancel" to "Abbrechen", "ok" to "OK", "save" to "Speichern", "delete" to "Löschen",
            "edit" to "Bearbeiten", "send" to "Senden", "online" to "online", "typing" to "schreibt…",
            "myStatus" to "Mein Status", "updates" to "Aktuelles", "calls" to "Anrufe",
            "archived" to "Archiviert", "blocked" to "Blockiert", "wallpaper" to "Hintergrundbild",
            "theme" to "Design",
        ),
        "fa" to table(
            "home" to "خانه", "status" to "وضعیت", "settings" to "تنظیمات",
            "chats" to "گفتگوها", "groups" to "گروه‌ها", "community" to "انجمن‌ها",
            "search" to "جستجو", "message" to "پیام", "appearance" to "ظاهر",
            "language" to "زبان", "normal" to "معمولی", "glass" to "شیشه‌ای",
            "style" to "سبک", "lookFeel" to "ظاهر و حس", "effects" to "جلوه‌ها",
            "longPress" to "فشار طولانی", "motionBlur" to "تاری حرکت", "text" to "متن",
            "fontEmoji" to "قلم و ایموجی", "profile" to "نمایه", "about" to "درباره",
            "support" to "پشتیبانی", "feedback" to "بازخورد", "sync" to "همگام‌سازی",
            "broadcast" to "پخش", "chat" to "گفتگو", "notifications" to "اعلان‌ها",
            "privacy" to "حریم خصوصی", "storage" to "فضای ذخیره", "help" to "راهنما",
            "cancel" to "لغو", "ok" to "باشه", "save" to "ذخیره", "delete" to "حذف",
            "edit" to "ویرایش", "send" to "ارسال", "online" to "آنلاین", "typing" to "در حال نوشتن…",
            "myStatus" to "وضعیت من", "updates" to "به‌روزرسانی‌ها", "calls" to "تماس‌ها",
            "archived" to "بایگانی", "blocked" to "مسدودها", "wallpaper" to "تصویر پس‌زمینه",
            "theme" to "تم",
        ),
        "pt" to table(
            "home" to "Início", "status" to "Status", "settings" to "Configurações",
            "chats" to "Conversas", "groups" to "Grupos", "community" to "Comunidades",
            "search" to "Pesquisar", "message" to "Mensagem", "appearance" to "Aparência",
            "language" to "Idioma", "normal" to "Normal", "glass" to "Vidro",
            "style" to "Estilo", "lookFeel" to "Visual", "effects" to "Efeitos",
            "longPress" to "Toque longo", "motionBlur" to "Desfoque de movimento", "text" to "Texto",
            "fontEmoji" to "Fonte e emoji", "profile" to "Perfil", "about" to "Sobre",
            "support" to "Suporte", "feedback" to "Feedback", "sync" to "Sincronizar",
            "broadcast" to "Transmissão", "chat" to "Conversa", "notifications" to "Notificações",
            "privacy" to "Privacidade", "storage" to "Armazenamento", "help" to "Ajuda",
            "cancel" to "Cancelar", "ok" to "OK", "save" to "Salvar", "delete" to "Excluir",
            "edit" to "Editar", "send" to "Enviar", "online" to "online", "typing" to "digitando…",
            "myStatus" to "Meu status", "updates" to "Atualizações", "calls" to "Ligações",
            "archived" to "Arquivadas", "blocked" to "Bloqueados", "wallpaper" to "Papel de parede",
            "theme" to "Tema",
        ),
        "hi" to table(
            "home" to "होम", "status" to "स्टेटस", "settings" to "सेटिंग्स",
            "chats" to "चैट", "groups" to "ग्रुप", "community" to "कम्युनिटी",
            "search" to "खोजें", "message" to "मैसेज", "appearance" to "दिखावट",
            "language" to "भाषा", "normal" to "नॉर्मल", "glass" to "ग्लास",
            "style" to "स्टाइल", "lookFeel" to "लुक और फील", "effects" to "इफेक्ट्स",
            "longPress" to "लॉन्ग प्रेस", "motionBlur" to "मोशन ब्लर", "text" to "टेक्स्ट",
            "fontEmoji" to "फॉन्ट और इमोजी", "profile" to "प्रोफ़ाइल", "about" to "बारे में",
            "support" to "सपोर्ट", "feedback" to "फीडबैक", "sync" to "सिंक",
            "broadcast" to "ब्रॉडकास्ट", "chat" to "चैट", "notifications" to "नोटिफ़िकेशन",
            "privacy" to "प्राइवेसी", "storage" to "स्टोरेज", "help" to "मदद",
            "cancel" to "रद्द करें", "ok" to "ठीक है", "save" to "सेव करें", "delete" to "डिलीट करें",
            "edit" to "बदलें", "send" to "भेजें", "online" to "ऑनलाइन", "typing" to "लिख रहा है…",
            "myStatus" to "मेरा स्टेटस", "updates" to "अपडेट्स", "calls" to "कॉल",
            "archived" to "आर्काइव", "blocked" to "ब्लॉक किए गए", "wallpaper" to "वॉलपेपर",
            "theme" to "थीम",
        ),
        "ur" to table(
            "home" to "ہوم", "status" to "اسٹیٹس", "settings" to "سیٹنگز",
            "chats" to "چیٹس", "groups" to "گروپس", "community" to "کمیونٹیز",
            "search" to "تلاش", "message" to "پیغام", "appearance" to "ظاہری شکل",
            "language" to "زبان", "normal" to "عام", "glass" to "شیشہ",
            "style" to "انداز", "lookFeel" to "لک اینڈ فیل", "effects" to "اثرات",
            "longPress" to "طویل دباؤ", "motionBlur" to "موشن بلر", "text" to "متن",
            "fontEmoji" to "فونٹ اور ایموجی", "profile" to "پروفائل", "about" to "بارے میں",
            "support" to "سپورٹ", "feedback" to "رائے", "sync" to "ہم آہنگی",
            "broadcast" to "نشریات", "chat" to "چیٹ", "notifications" to "اطلاعات",
            "privacy" to "رازداری", "storage" to "اسٹوریج", "help" to "مدد",
            "cancel" to "منسوخ", "ok" to "ٹھیک ہے", "save" to "محفوظ کریں", "delete" to "حذف کریں",
            "edit" to "ترمیم", "send" to "بھیجیں", "online" to "آن لائن", "typing" to "لکھ رہا ہے…",
            "myStatus" to "میرا اسٹیٹس", "updates" to "اپڈیٹس", "calls" to "کالز",
            "archived" to "محفوظ شدہ", "blocked" to "بلاک شدہ", "wallpaper" to "وال پیپر",
            "theme" to "تھیم",
        ),
        "bn" to table(
            "home" to "হোম", "status" to "স্ট্যাটাস", "settings" to "সেটিংস",
            "chats" to "চ্যাট", "groups" to "গ্রুপ", "community" to "কমিউনিটি",
            "search" to "খুঁজুন", "message" to "বার্তা", "appearance" to "চেহারা",
            "language" to "ভাষা", "normal" to "সাধারণ", "glass" to "গ্লাস",
            "style" to "স্টাইল", "lookFeel" to "লুক ও ফিল", "effects" to "এফেক্ট",
            "longPress" to "লং প্রেস", "motionBlur" to "মোশন ব্লার", "text" to "টেক্সট",
            "fontEmoji" to "ফন্ট ও ইমোজি", "profile" to "প্রোফাইল", "about" to "সম্পর্কে",
            "support" to "সাপোর্ট", "feedback" to "মতামত", "sync" to "সিঙ্ক",
            "broadcast" to "ব্রডকাস্ট", "chat" to "চ্যাট", "notifications" to "নোটিফিকেশন",
            "privacy" to "গোপনীয়তা", "storage" to "স্টোরেজ", "help" to "সাহায্য",
            "cancel" to "বাতিল", "ok" to "ঠিক আছে", "save" to "সংরক্ষণ", "delete" to "মুছুন",
            "edit" to "সম্পাদনা", "send" to "পাঠান", "online" to "অনলাইন", "typing" to "লিখছেন…",
            "myStatus" to "আমার স্ট্যাটাস", "updates" to "আপডেট", "calls" to "কল",
            "archived" to "আর্কাইভ", "blocked" to "ব্লক করা", "wallpaper" to "ওয়ালপেপার",
            "theme" to "থিম",
        ),
        "tr" to table(
            "home" to "Ana sayfa", "status" to "Durum", "settings" to "Ayarlar",
            "chats" to "Sohbetler", "groups" to "Gruplar", "community" to "Topluluklar",
            "search" to "Ara", "message" to "Mesaj", "appearance" to "Görünüm",
            "language" to "Dil", "normal" to "Normal", "glass" to "Cam",
            "style" to "Stil", "lookFeel" to "Görünüm ve his", "effects" to "Efektler",
            "longPress" to "Uzun basma", "motionBlur" to "Hareket bulanıklığı", "text" to "Metin",
            "fontEmoji" to "Yazı tipi ve emoji", "profile" to "Profil", "about" to "Hakkında",
            "support" to "Destek", "feedback" to "Geri bildirim", "sync" to "Senkronize et",
            "broadcast" to "Yayın", "chat" to "Sohbet", "notifications" to "Bildirimler",
            "privacy" to "Gizlilik", "storage" to "Depolama", "help" to "Yardım",
            "cancel" to "İptal", "ok" to "Tamam", "save" to "Kaydet", "delete" to "Sil",
            "edit" to "Düzenle", "send" to "Gönder", "online" to "çevrimiçi", "typing" to "yazıyor…",
            "myStatus" to "Durumum", "updates" to "Güncellemeler", "calls" to "Aramalar",
            "archived" to "Arşivlenenler", "blocked" to "Engellenenler", "wallpaper" to "Duvar kağıdı",
            "theme" to "Tema",
        ),
        "fr" to table(
            "home" to "Accueil", "status" to "Statut", "settings" to "Paramètres",
            "chats" to "Discussions", "groups" to "Groupes", "community" to "Communautés",
            "search" to "Rechercher", "message" to "Message", "appearance" to "Apparence",
            "language" to "Langue", "normal" to "Normal", "glass" to "Verre",
            "style" to "Style", "lookFeel" to "Apparence", "effects" to "Effets",
            "longPress" to "Appui long", "motionBlur" to "Flou de mouvement", "text" to "Texte",
            "fontEmoji" to "Police et emoji", "profile" to "Profil", "about" to "À propos",
            "support" to "Assistance", "feedback" to "Avis", "sync" to "Synchroniser",
            "broadcast" to "Diffusion", "chat" to "Discussion", "notifications" to "Notifications",
            "privacy" to "Confidentialité", "storage" to "Stockage", "help" to "Aide",
            "cancel" to "Annuler", "ok" to "OK", "save" to "Enregistrer", "delete" to "Supprimer",
            "edit" to "Modifier", "send" to "Envoyer", "online" to "en ligne", "typing" to "écrit…",
            "myStatus" to "Mon statut", "updates" to "Actus", "calls" to "Appels",
            "archived" to "Archivées", "blocked" to "Bloqués", "wallpaper" to "Fond d'écran",
            "theme" to "Thème",
        ),
        "it" to table(
            "home" to "Home", "status" to "Stato", "settings" to "Impostazioni",
            "chats" to "Chat", "groups" to "Gruppi", "community" to "Community",
            "search" to "Cerca", "message" to "Messaggio", "appearance" to "Aspetto",
            "language" to "Lingua", "normal" to "Normale", "glass" to "Vetro",
            "style" to "Stile", "lookFeel" to "Aspetto", "effects" to "Effetti",
            "longPress" to "Pressione prolungata", "motionBlur" to "Sfocatura movimento", "text" to "Testo",
            "fontEmoji" to "Font ed emoji", "profile" to "Profilo", "about" to "Info",
            "support" to "Supporto", "feedback" to "Feedback", "sync" to "Sincronizza",
            "broadcast" to "Broadcast", "chat" to "Chat", "notifications" to "Notifiche",
            "privacy" to "Privacy", "storage" to "Archiviazione", "help" to "Aiuto",
            "cancel" to "Annulla", "ok" to "OK", "save" to "Salva", "delete" to "Elimina",
            "edit" to "Modifica", "send" to "Invia", "online" to "online", "typing" to "sta scrivendo…",
            "myStatus" to "Il mio stato", "updates" to "Aggiornamenti", "calls" to "Chiamate",
            "archived" to "Archiviate", "blocked" to "Bloccati", "wallpaper" to "Sfondo",
            "theme" to "Tema",
        ),
        "zh" to table(
            "home" to "主页", "status" to "状态", "settings" to "设置",
            "chats" to "聊天", "groups" to "群组", "community" to "社区",
            "search" to "搜索", "message" to "消息", "appearance" to "外观",
            "language" to "语言", "normal" to "普通", "glass" to "玻璃",
            "style" to "风格", "lookFeel" to "外观与感觉", "effects" to "效果",
            "longPress" to "长按", "motionBlur" to "运动模糊", "text" to "文本",
            "fontEmoji" to "字体与表情", "profile" to "个人资料", "about" to "关于",
            "support" to "支持", "feedback" to "反馈", "sync" to "同步",
            "broadcast" to "广播", "chat" to "聊天", "notifications" to "通知",
            "privacy" to "隐私", "storage" to "存储", "help" to "帮助",
            "cancel" to "取消", "ok" to "确定", "save" to "保存", "delete" to "删除",
            "edit" to "编辑", "send" to "发送", "online" to "在线", "typing" to "正在输入…",
            "myStatus" to "我的状态", "updates" to "动态", "calls" to "通话",
            "archived" to "已归档", "blocked" to "已屏蔽", "wallpaper" to "壁纸",
            "theme" to "主题",
        ),
        "ro" to table(
            "home" to "Acasă", "status" to "Stare", "settings" to "Setări",
            "chats" to "Chat-uri", "groups" to "Grupuri", "community" to "Comunități",
            "search" to "Caută", "message" to "Mesaj", "appearance" to "Aspect",
            "language" to "Limbă", "normal" to "Normal", "glass" to "Sticlă",
            "style" to "Stil", "lookFeel" to "Aspect", "effects" to "Efecte",
            "longPress" to "Apăsare lungă", "motionBlur" to "Estompare mișcare", "text" to "Text",
            "fontEmoji" to "Font și emoji", "profile" to "Profil", "about" to "Despre",
            "support" to "Asistență", "feedback" to "Feedback", "sync" to "Sincronizare",
            "broadcast" to "Difuzare", "chat" to "Chat", "notifications" to "Notificări",
            "privacy" to "Confidențialitate", "storage" to "Stocare", "help" to "Ajutor",
            "cancel" to "Anulează", "ok" to "OK", "save" to "Salvează", "delete" to "Șterge",
            "edit" to "Editează", "send" to "Trimite", "online" to "online", "typing" to "scrie…",
            "myStatus" to "Starea mea", "updates" to "Noutăți", "calls" to "Apeluri",
            "archived" to "Arhivate", "blocked" to "Blocați", "wallpaper" to "Tapet",
            "theme" to "Temă",
        ),
        "nl" to table(
            "home" to "Home", "status" to "Status", "settings" to "Instellingen",
            "chats" to "Chats", "groups" to "Groepen", "community" to "Community's",
            "search" to "Zoeken", "message" to "Bericht", "appearance" to "Weergave",
            "language" to "Taal", "normal" to "Normaal", "glass" to "Glas",
            "style" to "Stijl", "lookFeel" to "Uiterlijk", "effects" to "Effecten",
            "longPress" to "Lang indrukken", "motionBlur" to "Bewegingsonscherpte", "text" to "Tekst",
            "fontEmoji" to "Lettertype & emoji", "profile" to "Profiel", "about" to "Over",
            "support" to "Ondersteuning", "feedback" to "Feedback", "sync" to "Synchroniseren",
            "broadcast" to "Broadcast", "chat" to "Chat", "notifications" to "Meldingen",
            "privacy" to "Privacy", "storage" to "Opslag", "help" to "Help",
            "cancel" to "Annuleren", "ok" to "OK", "save" to "Opslaan", "delete" to "Verwijderen",
            "edit" to "Bewerken", "send" to "Verzenden", "online" to "online", "typing" to "typt…",
            "myStatus" to "Mijn status", "updates" to "Updates", "calls" to "Oproepen",
            "archived" to "Gearchiveerd", "blocked" to "Geblokkeerd", "wallpaper" to "Achtergrond",
            "theme" to "Thema",
        ),
    )
}
