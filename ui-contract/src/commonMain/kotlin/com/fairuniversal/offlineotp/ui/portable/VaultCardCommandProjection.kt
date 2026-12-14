package com.fairuniversal.offlineotp.ui.portable

class VaultCardCommandFacts(
    val detailsVisible: Boolean = true, val revealed: Boolean = false, val isOtp: Boolean = false,
    val hasCode: Boolean = false, val copyable: Boolean = false, val account: Boolean = false,
    val password: Boolean = false, val pin: Boolean = false, val counter: Boolean = false,
    val email: Boolean = false, val editable: Boolean = true
)
enum class VaultCardCommandWord(val fallback: String) {
    MOVE_UP("Move up"), MOVE_DOWN("Move down"), PRIVACY_HIDE("Hide entry"), PRIVACY_REVEAL("Show entry"),
    COPY_TOKEN("Copy Token"), COPY_CONTENT("Copy"), COPY_ACCOUNT("Copy Account"), COPY_PASSWORD("Copy Password"),
    PIN("Enter PIN"), STEP("Next code"), HIDE("Hide"), REVEAL("Reveal"), EMAIL_DETAILS("Connection details"), EDIT("Edit")
}

/** Sole action-order/visibility owner for both portable and JVM cards. */
object VaultCardCommandProjection {
    fun commands(facts: VaultCardCommandFacts, capabilities: Set<String>, title: String,
                 word: (VaultCardCommandWord) -> String = { it.fallback },
                 description: (String, String) -> String = { label, name -> "$label for $name" },
                 specialDescription: (String) -> String? = { null }): List<VaultCardCommand> = buildList {
        fun addCommand(key: String, text: VaultCardCommandWord, enabled: Boolean = true, longPress: String? = null) {
            if (key !in capabilities) return
            val label = word(text)
            add(VaultCardCommand(key, label, specialDescription(key) ?: description(label, title), enabled, longPress))
        }
        addCommand(PortableCardCommands.MOVE_UP, VaultCardCommandWord.MOVE_UP)
        addCommand(PortableCardCommands.MOVE_DOWN, VaultCardCommandWord.MOVE_DOWN)
        addCommand(PortableCardCommands.PRIVACY, if (facts.detailsVisible) VaultCardCommandWord.PRIVACY_HIDE else VaultCardCommandWord.PRIVACY_REVEAL)
        if (facts.detailsVisible) {
            if (facts.hasCode || facts.copyable) addCommand(PortableCardCommands.COPY,
                if (facts.hasCode) VaultCardCommandWord.COPY_TOKEN else VaultCardCommandWord.COPY_CONTENT, facts.copyable)
            if (facts.account) addCommand(PortableCardCommands.COPY_ACCOUNT, VaultCardCommandWord.COPY_ACCOUNT)
            if (facts.password) addCommand(PortableCardCommands.COPY_PASSWORD, VaultCardCommandWord.COPY_PASSWORD)
            if (facts.pin) addCommand(PortableCardCommands.PIN, VaultCardCommandWord.PIN)
            if (facts.counter) addCommand(PortableCardCommands.STEP, VaultCardCommandWord.STEP,
                longPress = PortableCardCommands.COUNTER.takeIf { it in capabilities })
        }
        if ((!facts.detailsVisible && PortableCardCommands.PRIVACY !in capabilities) ||
            (facts.detailsVisible && (facts.hasCode || !facts.isOtp)))
            addCommand(PortableCardCommands.REVEAL, if (facts.revealed) VaultCardCommandWord.HIDE else VaultCardCommandWord.REVEAL)
        if (facts.detailsVisible && facts.revealed) {
            if (facts.email) addCommand(PortableCardCommands.EMAIL_DETAILS, VaultCardCommandWord.EMAIL_DETAILS)
            if (facts.editable) addCommand(PortableCardCommands.EDIT, VaultCardCommandWord.EDIT)
        }
    }
}
