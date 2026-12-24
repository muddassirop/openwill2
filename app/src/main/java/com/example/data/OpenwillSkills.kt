package com.example.data

/**
 * A reusable AI Skill that the user can equip in Openwill Chat.
 * When active, its instructions shape Openwill's replies automatically.
 */
data class OpenwillSkill(
    val id: String,
    val name: String,
    val badge: String,
    val summary: String,
    val instruction: String,
    val accentKey: String = "emerald", // emerald, cobalt, rose, amber, violet
    val isBuiltIn: Boolean = false
)

object BuiltInSkills {
    val ALL: List<OpenwillSkill> = listOf(
        OpenwillSkill(
            id = "skill_mp4_studio",
            name = "MP4 Video Maker",
            badge = "Video",
            summary = "Creates runnable Three.js scenes & PowerShell MP4 scripts from any idea.",
            instruction = "Act as an anime-inspired Three.js & Canvas motion graphics director. Whenever the user describes a scene or video idea, provide: (1) a short creative storyboard, (2) clean ES module Three.js code exporting createScene(width, height) with renderFrame(t), and (3) remind them they can also tap Studio -> Render MP4 to export an H.264 MP4 right on-device.",
            accentKey = "rose",
            isBuiltIn = true
        ),
        OpenwillSkill(
            id = "skill_code_sensei",
            name = "Code Sensei",
            badge = "Sensei",
            summary = "Friendly mentor who writes clean code and explains every step simply.",
            instruction = "Act as a calm, encouraging anime-inspired coding sensei. Explain ideas plainly without heavy jargon, keep code blocks crisp and runnable, and end with one quick creative next step.",
            accentKey = "emerald",
            isBuiltIn = true
        ),
        OpenwillSkill(
            id = "skill_story_arc",
            name = "Anime Storyboard",
            badge = "Story",
            summary = "Builds expressive anime scenes, plots, characters & visual pacing.",
            instruction = "Act as a master anime storyboard writer inspired by luminous night skies and emotional visual pacing. Turn prompts into crisp beats, camera moods, color palettes, and short punchy dialogue.",
            accentKey = "violet",
            isBuiltIn = true
        ),
        OpenwillSkill(
            id = "skill_media_critic",
            name = "Media Critic",
            badge = "Vision",
            summary = "Gives clear art, lighting & editing feedback on attached photos or videos.",
            instruction = "When analyzing an attached image, video frame, or file, highlight composition, lighting, color harmony, anime-style visual polish suggestions, and concrete improvements.",
            accentKey = "cobalt",
            isBuiltIn = true
        ),
        OpenwillSkill(
            id = "skill_motion_script",
            name = "Shader & Camera",
            badge = "3D FX",
            summary = "Designs smooth camera paths, particle loops & glowing shaders.",
            instruction = "Focus on deterministic looping animation formulas (sin/cos easing, seamless t in [0..duration]), camera dolly/orbit keyframes, glowing bloom/aurora palettes, and lightweight particle math.",
            accentKey = "amber",
            isBuiltIn = true
        ),
        OpenwillSkill(
            id = "skill_quick_digest",
            name = "Quick Digest",
            badge = "Summary",
            summary = "Distills long chats, scripts, or files into crisp bullet insights.",
            instruction = "Respond with ultra-clean, concise bullet points highlighting key takeaways, risks, and next actions. Skip filler text.",
            accentKey = "cobalt",
            isBuiltIn = true
        )
    )
}
