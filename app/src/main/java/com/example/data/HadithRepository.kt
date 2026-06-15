package com.example.data

import java.util.Calendar

data class Hadith(
    val arabic: String,
    val translation: String,
    val source: String,
    val theme: String
)

object HadithRepository {
    val hadiths = listOf(
        Hadith(
            arabic = "إِنَّمَا الأَعْمَالُ بِالنِّيَّاتِ، وَإِنَّمَا لِكُلِّ امْرِئٍ مَا نَوَى",
            translation = "Sesungguhnya setiap amalan itu bergantung pada niatnya, dan sesungguhnya setiap orang hanya akan mendapatkan apa yang ia niatkan.",
            source = "HR. Bukhari no. 1 & Muslim no. 1907",
            theme = "Keikhlasan & Niat"
        ),
        Hadith(
            arabic = "لاَ يَرْحَمُ اللَّهُ مَنْ لاَ يَرْحَمُ النَّاسَ",
            translation = "Allah tidak akan menyayangi siapa saja yang tidak mempunyai rasa kasih sayang kepada sesama manusia.",
            source = "HR. Bukhari no. 7376 & Muslim no. 2319",
            theme = "Kasih Sayang & Kemanusiaan"
        ),
        Hadith(
            arabic = "لاَ تَحْقِرَنَّ مِنَ الْمَعْرُوفِ شَيْئًا وَلَوْ أَنْ تَلْقَى أَخَاكَ بِوَجْهٍ طَلْقٍ",
            translation = "Janganlah sekali-kali engkau meremehkan suatu kebaikan sedikit pun, meskipun rupa kebaikan itu hanya sekadar menyambut saudaramu dengan wajah yang berseri-seri.",
            source = "HR. Muslim no. 2626",
            theme = "Senyum & Keramahan"
        ),
        Hadith(
            arabic = "مَنْ كَانَ يُؤْمِنُ بِاللَّهِ وَالْيَوْمِ الآخِرِ فَلْيَقُلْ خَيْرًا أَوْ لِيَصْمُتْ",
            translation = "Barangsiapa yang beriman kepada Allah dan hari akhir, maka berkatalah yang baik atau (jika tidak mampu) hendaklah ia diam.",
            source = "HR. Bukhari no. 6018 & Muslim no. 47",
            theme = "Menjaga Lisan"
        ),
        Hadith(
            arabic = "مَنْ كَانَ يُؤْمِنُ بِاللَّهِ وَالْيَوْمِ الآخِرِ فَلاَ يُؤْذِ جَارَهُ",
            translation = "Barangsiapa yang beriman kepada Allah dan hari akhir, janganlah sekali-kali ia menyakiti atau mengganggu tetangganya.",
            source = "HR. Bukhari no. 5185 & Muslim no. 47",
            theme = "Hak Bertetangga"
        ),
        Hadith(
            arabic = "مَنْ سَلَكَ طَرِيقًا يَلْتَمِسُ فِيهِ عِلْمًا سَهَّلَ اللَّهُ لَهُ بِهِ طَرِيقًا إِلَى الْجَنَّةِ",
            translation = "Barangsiapa menempuh suatu jalan demi mencari dan menuntut ilmu, maka Allah akan memudahkan baginya jalan menuju surga.",
            source = "HR. Muslim no. 2699",
            theme = "Keutamaan Menuntut Ilmu"
        ),
        Hadith(
            arabic = "يَسِّرُوا وَلاَ تُعَسِّرُوا، وَبَشِّرُوا وَلاَ تُنَفِّرُوا",
            translation = "Mudahkanlah setiap urusan dan janganlah kamu mempersulitnya. Berilah kabar-kabar yang gembira dan janganlah membuat orang lain menjauh.",
            source = "HR. Bukhari no. 69 & Muslim no. 1734",
            theme = "Kemudahan Agama"
        ),
        Hadith(
            arabic = "مَنْ نَفَّسَ عَنْ مُؤْمِنٍ كُرْبَةً مِنْ كُرَبِ الدُّنْيَا نَفَّسَ اللَّهُ عَنْهُ كُرْبَةً مِنْ كُرَبِ يَوْمِ الْقِيَامةِ",
            translation = "Barangsiapa yang membantu melepaskan satu kesusahan seorang mukmin di dunia, niscaya Allah akan melepaskan darinya satu kesusahan pada hari kiamat.",
            source = "HR. Muslim no. 2699",
            theme = "Tolong Menolong"
        ),
        Hadith(
            arabic = "المُسْلِمُ مَنْ سَلِمَ المُسْلِمُونَ مِنْ لِسَانِهِ وَيَدِهِ",
            translation = "Seorang muslim sejati adalah dia yang membuat orang-orang muslim lainnya merasa aman dan selamat dari gangguan lisan serta tangannya.",
            source = "HR. Bukhari no. 10 & Muslim no. 40",
            theme = "Akhlak Mulia"
        )
    )

    fun getHadithOfTheDay(): Hadith {
        val calendar = Calendar.getInstance()
        val dayOfYear = calendar.get(Calendar.DAY_OF_YEAR)
        val index = dayOfYear % hadiths.size
        return hadiths[index]
    }

    fun getRandomHadith(exclude: Hadith? = null): Hadith {
        val filtered = if (exclude != null) hadiths.filter { it != exclude } else hadiths
        if (filtered.isEmpty()) return hadiths.random()
        return filtered.random()
    }
}
