package com.brinworks.filecheck.engine

/**
 * 브린가드 V5 가디언 캐릭터 선택지.
 * 기본은 남자 · 차니이며, 설정에서 여자 · 라니로 바꾸실 수 있습니다.
 * 두 캐릭터 모두 같은 민트빛 로봇 가디언(로봇 강아지)과 함께합니다.
 */
enum class GuardianCharacter(
    val key: String,
    val displayName: String,
    val genderLabel: String,
    val optionLabel: String
) {
    MALE_CHANI("chani", "차니", "남자", "남자 · 차니"),
    FEMALE_RANI("rani", "라니", "여자", "여자 · 라니");

    companion object {
        val DEFAULT = MALE_CHANI

        fun fromKey(key: String?): GuardianCharacter =
            entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}

/** 캐릭터에 맞는 히어로 그림과 호칭을 돌려주는 순수 도우미. */
object GuardianProfile {

    enum class Artwork { CHANI_WITH_DOG, RANI_WITH_DOG }

    fun artworkFor(character: GuardianCharacter): Artwork = when (character) {
        GuardianCharacter.MALE_CHANI -> Artwork.CHANI_WITH_DOG
        GuardianCharacter.FEMALE_RANI -> Artwork.RANI_WITH_DOG
    }

    /** 말풍선에 쓰는 호칭입니다. (예: "차니와 로봇 가디언") */
    fun companionLine(character: GuardianCharacter): String =
        "${character.displayName}와 로봇 가디언"

    /** 다른 가디언 캐릭터를 고르면 바뀌는 인사말입니다. */
    fun greet(character: GuardianCharacter): String = when (character) {
        GuardianCharacter.MALE_CHANI -> "차니가 로봇 가디언과 함께 기기를 살피고 있습니다."
        GuardianCharacter.FEMALE_RANI -> "라니가 로봇 가디언과 함께 기기를 살피고 있습니다."
    }
}
