package com.fairuniversal.offlineotp.ui.portable

class VaultCardCommandFacts(
    val revealed: Boolean = false,
    val hasCode: Boolean = false, val copyable: Boolean = false, val account: Boolean = false,
    val password: Boolean = false, val pin: Boolean = false, val counter: Boolean = false,
    val email: Boolean = false, val editable: Boolean = true
)
/**
 * Sole action-order/visibility owner for both portable and JVM cards.
 *
 * A concealed card can be moved and revealed and nothing else: no value it holds can be copied,
 * edited or opened until the user reveals it, on every build.
 */
object VaultCardCommandProjection {
    fun commands(facts: VaultCardCommandFacts, capabilities: Set<String>, title: String,
                 word: (VaultCardCommandWord) -> String = { it.fallback },
                 description: (String, String) -> String = CardCommandStrings::description,
                 specialDescription: (String) -> String? = { null }): List<VaultCardCommand> = buildList {
        fun addCommand(key: String, text: VaultCardCommandWord, enabled: Boolean = true, longPress: String? = null) {
            if (key !in capabilities) return
            val label = word(text)
            add(VaultCardCommand(key, label, specialDescription(key) ?: description(label, title), enabled, longPress))
        }
        addCommand(PortableCardCommands.MOVE_UP, VaultCardCommandWord.MOVE_UP)
        addCommand(PortableCardCommands.MOVE_DOWN, VaultCardCommandWord.MOVE_DOWN)
        if (facts.revealed) {
            if (facts.hasCode || facts.copyable) addCommand(PortableCardCommands.COPY,
                if (facts.hasCode) VaultCardCommandWord.COPY_TOKEN else VaultCardCommandWord.COPY_CONTENT, facts.copyable)
            if (facts.account) addCommand(PortableCardCommands.COPY_ACCOUNT, VaultCardCommandWord.COPY_ACCOUNT)
            if (facts.password) addCommand(PortableCardCommands.COPY_PASSWORD, VaultCardCommandWord.COPY_PASSWORD)
            if (facts.pin) addCommand(PortableCardCommands.PIN, VaultCardCommandWord.PIN)
            if (facts.counter) addCommand(PortableCardCommands.STEP, VaultCardCommandWord.STEP,
                longPress = PortableCardCommands.COUNTER.takeIf { it in capabilities })
        }
        addCommand(PortableCardCommands.REVEAL, if (facts.revealed) VaultCardCommandWord.HIDE else VaultCardCommandWord.REVEAL)
        if (facts.revealed) {
            if (facts.email) addCommand(PortableCardCommands.EMAIL_DETAILS, VaultCardCommandWord.EMAIL_DETAILS)
            if (facts.editable) addCommand(PortableCardCommands.EDIT, VaultCardCommandWord.EDIT)
        }
    }
}
