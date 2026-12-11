package com.example.data

enum class VoiceStylePreset(
    val id: String,
    val label: String,
    val categoryTag: String,
    val shortDesc: String,
    val deliveryCue: String,
    val geminiStyleDirective: String,
    val polishGuidance: String
) {
    AKRAB(
        id = "akrab",
        label = "Akrab",
        categoryTag = "Sosmed · Akrab",
        shortDesc = "Santai, dekat, terasa seperti ngobrol langsung di Reels, TikTok, atau Shorts.",
        deliveryCue = "Intonasi kasual, ekspresif alami, ritme percakapan dekat seperti teman bercerita.",
        geminiStyleDirective = "friendly, casual, approachable early-30s Indonesian male social media creator voice, conversational close-mic studio acoustics, natural warmth, relaxed relatable rhythm, crisp clarity",
        polishGuidance = "Gaya sosmed yang akrab, santai, pakai bahasa sehari-hari yang dekat dengan audiens (aku/kamu), hook pembuka menarik, kalimat pendek yang enak didengar di TikTok/Reels."
    ),
    HANGAT(
        id = "hangat",
        label = "Hangat",
        categoryTag = "Sosmed · Hangat",
        shortDesc = "Lembut, empatik, tulus, cocok untuk storytelling, refleksi & konten motivasi.",
        deliveryCue = "Nada bariton lembut, menenangkan, artikulasi halus dengan jeda napas yang tulus.",
        geminiStyleDirective = "warm, gentle, empathetic early-30s Indonesian male storyteller voice, intimate close-mic dry acoustics, soft reassuring tone, smooth unhurried cadence, heartfelt natural expression",
        polishGuidance = "Gaya storytelling sosmed yang hangat, empatik, menyentuh hati, mengalir lembut dengan koma dan elipsis (...) sebagai jeda emosional yang natural."
    ),
    MISTERIUS(
        id = "misterius",
        label = "Misterius",
        categoryTag = "Sosmed · Misterius",
        shortDesc = "Dalam, tenang, memikat rasa penasaran untuk hook Dark Psikologi & misteri.",
        deliveryCue = "Close-mic dalam, sedikit misterius, micro-pause sebelum kata kunci, intonasi turun tegas.",
        geminiStyleDirective = "calm, deep, subtly mysterious early-30s Indonesian male close-mic studio voice, dry acoustics, crisp articulation, low intriguing tension, deliberate micro-pauses before key words, confident downward inflections, zero exaggeration",
        polishGuidance = "Gaya sosmed misterius & dark psikologi: pembuka memancing rasa penasaran, kalimat tenang tapi menusuk, gunakan elipsis (...) untuk micro-pause sebelum kata kunci."
    ),
    INFORMATIF(
        id = "informatif",
        label = "Informatif",
        categoryTag = "Sosmed · Informatif",
        shortDesc = "Jelas, lugas, terstruktur, pas untuk edukasi, fakta singkat & video insight.",
        deliveryCue = "Artikulasi bersih ala presenter digital, tempo stabil, penekanan jelas pada poin penting.",
        geminiStyleDirective = "clear, articulate, informative early-30s Indonesian male presenter voice, dry broadcast studio acoustics, confident objective tone, clean phrasing, engaging well-paced social media explainer delivery",
        polishGuidance = "Gaya edukasi sosmed yang informatif, terstruktur, padat, mudah dipahami dalam sekali dengar tanpa bertele-tele, dengan penekanan kata kunci yang jelas."
    ),
    ANALITIS(
        id = "analitis",
        label = "Analitis",
        categoryTag = "Psikologi · Analitis",
        shortDesc = "Berwibawa, tajam, objektif & dingin untuk bedah pola pikir dan dinamika sosial.",
        deliveryCue = "Bariton awal 30-an berwibawa, dry studio, artikulasi tajam, nol dramatisasi berlebihan.",
        geminiStyleDirective = "calm, deep, authoritative early-30s Indonesian male close-mic dry studio voice, crisp articulation, analytical tone, confident downward inflections, subtle micro-pauses before key words, zero theatrical exaggeration",
        polishGuidance = "Gaya monolog analitis dark psikologi yang tajam, tenang, objektif, berwibawa, tanpa drama berlebihan."
    );

    companion object {
        fun default(): VoiceStylePreset = MISTERIUS
    }
}
