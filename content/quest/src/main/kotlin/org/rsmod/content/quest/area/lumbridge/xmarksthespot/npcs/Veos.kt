package org.rsmod.content.quest.area.lumbridge.xmarksthespot.npcs

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.lumbridge.xmarksthespot.XMarksTheSpotQuest
import org.rsmod.content.quest.area.lumbridge.xmarksthespot.XMarksTheSpotQuest.Companion.BOBS_SCROLL
import org.rsmod.content.quest.area.lumbridge.xmarksthespot.XMarksTheSpotQuest.Companion.CASKET
import org.rsmod.content.quest.area.lumbridge.xmarksthespot.XMarksTheSpotQuest.Companion.CIPHER_SCROLL
import org.rsmod.content.quest.area.lumbridge.xmarksthespot.XMarksTheSpotQuest.Companion.CLUE_ITEMS
import org.rsmod.content.quest.area.lumbridge.xmarksthespot.XMarksTheSpotQuest.Companion.COIN_REWARD
import org.rsmod.content.quest.area.lumbridge.xmarksthespot.XMarksTheSpotQuest.Companion.LAMP
import org.rsmod.content.quest.area.lumbridge.xmarksthespot.XMarksTheSpotQuest.Companion.ORB
import org.rsmod.content.quest.area.lumbridge.xmarksthespot.XMarksTheSpotQuest.Companion.SCROLL_BOX
import org.rsmod.content.quest.area.lumbridge.xmarksthespot.XMarksTheSpotQuest.Companion.STAGE_ACCEPTED
import org.rsmod.content.quest.area.lumbridge.xmarksthespot.XMarksTheSpotQuest.Companion.STAGE_BOBS_CLUE
import org.rsmod.content.quest.area.lumbridge.xmarksthespot.XMarksTheSpotQuest.Companion.STAGE_CASKET
import org.rsmod.content.quest.area.lumbridge.xmarksthespot.XMarksTheSpotQuest.Companion.STAGE_CIPHER_CLUE
import org.rsmod.content.quest.area.lumbridge.xmarksthespot.XMarksTheSpotQuest.Companion.STAGE_DELIVERED
import org.rsmod.content.quest.area.lumbridge.xmarksthespot.XMarksTheSpotQuest.Companion.STAGE_MAP_CLUE
import org.rsmod.content.quest.area.lumbridge.xmarksthespot.XMarksTheSpotQuest.Companion.STAGE_NOT_STARTED
import org.rsmod.content.quest.area.lumbridge.xmarksthespot.XMarksTheSpotQuest.Companion.STAGE_ORB_CLUE
import org.rsmod.content.quest.area.lumbridge.xmarksthespot.coinsGiven
import org.rsmod.content.quest.area.lumbridge.xmarksthespot.lampUsed
import org.rsmod.content.quest.area.lumbridge.xmarksthespot.metVeos
import org.rsmod.content.quest.area.lumbridge.xmarksthespot.owns
import org.rsmod.content.quest.area.lumbridge.xmarksthespot.scrollBoxGiven
import org.rsmod.content.quest.manager.afterQuestScroll
import org.rsmod.content.quest.manager.startQuestPrompt
import org.rsmod.game.inv.InvObj
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Veos
@Inject
constructor(private val xMarks: XMarksTheSpotQuest, private val objRepo: ObjRepository) :
    PluginScript() {

    private val quest
        get() = xMarks.quest

    override fun ScriptContext.startup() {
        onOpNpc1("npc.veos_lumbridge") { startDialogue(it.npc) { veosLumbridge() } }
    }

    private suspend fun Dialogue.veosLumbridge() {
        when (xMarks.stage(player)) {
            STAGE_NOT_STARTED -> beforeQuest()
            STAGE_ACCEPTED -> readyToHelp()
            in STAGE_BOBS_CLUE..STAGE_CIPHER_CLUE -> treasureHuntCheckIn(atSarim = false)
        }
    }

    /** Port Sarim Veos: returns `false` when he has nothing quest-related to say. */
    suspend fun Dialogue.veosSarimQuest(): Boolean {
        when (xMarks.stage(player)) {
            STAGE_NOT_STARTED -> return false
            STAGE_ACCEPTED -> readyToHelp()
            in STAGE_BOBS_CLUE..STAGE_CIPHER_CLUE -> treasureHuntCheckIn(atSarim = true)
            STAGE_CASKET -> deliverCasket()
            STAGE_DELIVERED -> rewardConversation()
            else -> return reclaimRewards()
        }
        return true
    }

    private suspend fun Dialogue.beforeQuest() {
        chatNpc(happy, "Hello there.")
        if (player.metVeos) {
            chatPlayer(quiz, "Hello Veos. What brings you to Lumbridge?")
            chatNpc(
                neutral,
                "I'm here on a bit of a treasure hunt. Back in Kourend I came across a scroll. I " +
                    "believe it will lead me to something of great value.",
            )
            explainBlocker()
            offerHelp()
            return
        }
        when (choice3("Who are you?", 1, "I'm looking for a quest.", 2, "I have to go.", 3)) {
            1 -> {
                chatPlayer(quiz, "Who are you?")
                chatNpc(
                    happy,
                    "The name's Veos. I'm a treasure hunter from the wondrous Kingdom of Great " +
                        "Kourend.",
                )
                introduceKourend()
            }
            2 -> {
                chatNpc(
                    neutral,
                    "Hmmm. Well, now that you mention it, I could use a hand. The name's Veos. " +
                        "I'm a treasure hunter from the wondrous Kingdom of Great Kourend.",
                )
                introduceKourend()
            }
            3 -> chatPlayer(neutral, "I have to go.")
        }
    }

    private suspend fun Dialogue.introduceKourend() {
        chatPlayer(quiz, "Great Kourend? Where's that?")
        chatNpc(happy, "Far across the sea to the west. It's a truly magnificent place.")
        chatPlayer(quiz, "Interesting. So what brings you to Lumbridge?")
        chatNpc(
            neutral,
            "I'm on a hunt. A hunt for treasure. Back home in Great Kourend I came across a " +
                "scroll, and I believe it will lead me to something of great value.",
        )
        explainBlocker()
        offerHelp()
    }

    private suspend fun Dialogue.explainBlocker() {
        chatNpc(
            neutral,
            "Alas, I've hit a bit of a blocker. The scroll has led me here but as I don't really " +
                "know the area, I'm not sure what to do next.",
        )
    }

    private suspend fun Dialogue.offerHelp() {
        if (!choice2("Can I help?", true, "Well good luck with it.", false)) {
            chatPlayer(happy, "Well good luck with it.")
            return
        }
        chatPlayer(quiz, "Can I help?")
        chatNpc(
            neutral,
            "Hmmm. Maybe you can. You probably know this area better than I do. You might be " +
                "able to work the scroll out. I'll be able to reward you if you help.",
        )
        if (!startQuestPrompt(quest)) {
            chatPlayer(neutral, "I'm good thanks.")
            chatNpc(neutral, "Fair enough. I'll be here if you change your mind.")
            return
        }
        chatPlayer(happy, "Sounds good, what should I do?")
        with(xMarks) { access.setStage(STAGE_ACCEPTED) }
        handOverScroll()
    }

    private suspend fun Dialogue.readyToHelp() {
        chatNpc(quiz, "Ready to help with this treasure hunt?")
        chatPlayer(quiz, "What do you need me to do?")
        handOverScroll()
    }

    private suspend fun Dialogue.handOverScroll() {
        if (player.inv.freeSpace() == 0) {
            chatNpc(
                neutral,
                "First you'll need to make some room in your inventory. Once you have, you can " +
                    "take a look at this scroll.",
            )
            return
        }
        access.invAddOrDrop(objRepo, BOBS_SCROLL)
        with(xMarks) { access.setStage(STAGE_BOBS_CLUE) }
        chatNpc(
            neutral,
            "Take this scroll. It should lead you to the treasure I seek. Once you've found " +
                "it, meet me at my ship. It's docked at the northernmost pier in Port Sarim.",
        )
        objbox(BOBS_SCROLL, "Veos has given you a scroll.")
        chatPlayer(quiz, "Awesome. Anything else I should know?")
        chatNpc(
            neutral,
            "You'll probably want a spade, I find they're pretty much always needed when it " +
                "comes to hunting treasure. Check the general store if you don't have one.",
        )
        if (player.metVeos) {
            chatNpc(
                neutral,
                "I'll be sticking around here a little longer before heading back to my ship. If " +
                    "you need extra guidance with anything, just let me know and I'll see what I " +
                    "can do.",
            )
        } else {
            chatNpc(neutral, "If you need any extra help, just let me know.")
        }
        chatPlayer(happy, "Okay, thanks Veos.")
        chatNpc(happy, "Good luck.")
    }

    private suspend fun Dialogue.treasureHuntCheckIn(atSarim: Boolean) {
        chatNpc(happy, "Hello there.")
        chatPlayer(happy, "Hello Veos.")
        if (returnLostClue()) {
            return
        }
        if (!atSarim && !choosesQuestTopic()) {
            return
        }
        chatPlayer(neutral, "Let's talk about my quest.")
        chatNpc(quiz, "How's the treasure hunt going?")
        if (!choice2("I could do with some extra help.", true, "I'm still working on it.", false)) {
            chatPlayer(neutral, "I'm still working on it.")
            keepAtIt(atSarim)
            return
        }
        chatPlayer(neutral, "I could do with some extra help.")
        val stage = xMarks.stage(player)
        if (stage == STAGE_ORB_CLUE) {
            objbox(ORB, "You show the orb to Veos.")
        } else {
            objbox(CIPHER_SCROLL, "You show the scroll to Veos.")
        }
        when (stage) {
            STAGE_BOBS_CLUE ->
                chatNpc(
                    neutral,
                    "This is the scroll I gave you. I don't know how to solve it I'm afraid. " +
                        "Maybe look for someone called Bob?",
                )
            STAGE_MAP_CLUE ->
                chatNpc(
                    neutral,
                    "Looks like a map to me. I'd assume the X marks where you need to dig.",
                )
            STAGE_ORB_CLUE ->
                chatNpc(
                    neutral,
                    "Interesting... These are quite rare. They work using temperature. The " +
                        "closer you are to the treasure, the hotter the orb.",
                )
            else ->
                chatNpc(
                    neutral,
                    "Ah a cipher. I've seen these before. Try shifting the letters one to the " +
                        "left or right. That normally works.",
                )
        }
    }

    private suspend fun Dialogue.choosesQuestTopic(): Boolean {
        val topic =
            choice3(
                "Let's talk about my quest.",
                1,
                "Tell me more about Great Kourend.",
                2,
                "See you later.",
                3,
            )
        if (topic == 1) return true
        if (topic == 2) {
            chatPlayer(quiz, "Tell me more about Great Kourend.")
            describeKourend()
            if (choice2("Let's talk about my quest.", true, "See you later.", false)) return true
        }
        chatPlayer(neutral, "See you later.")
        return false
    }

    suspend fun Dialogue.describeKourend(fromKourend: Boolean = false) {
        val opening =
            if (fromKourend) {
                "Certainly. The Kingdom of Great Kourend is made up of five main cities."
            } else {
                "Great Kourend is a magnificent kingdom comprising of five cities."
            }
        chatNpc(
            neutral,
            "$opening They are the cities of Arceuus, Lovakengj, Shayzien, Piscarilius and " +
                "Hosidius. Each city is ruled by one of the five houses of Kourend.",
        )
        chatNpc(
            neutral,
            "At one time, the kingdom as a whole was ruled over by a king or queen that the " +
                "five houses answered to.",
        )
        val king = if (fromKourend) "our" else "the"
        chatNpc(
            neutral,
            "However, since $king last King died 20 years ago, the kingdom has instead been ruled " +
                "by the Kourend Council.",
        )
    }

    private suspend fun Dialogue.keepAtIt(atSarim: Boolean) {
        if (atSarim) {
            chatNpc(neutral, "Well, keep at it. Once you've found the treasure, bring it to me.")
        } else {
            chatNpc(
                neutral,
                "Well keep at it. Once you've found the treasure, meet me at my ship. It's " +
                    "docked at the northernmost pier in Port Sarim.",
            )
        }
    }

    private suspend fun Dialogue.returnLostClue(): Boolean {
        val clue = CLUE_ITEMS[xMarks.stage(player)] ?: return false
        if (player.owns(clue)) {
            return false
        }
        val noun = if (clue == ORB) "orb" else "scroll"
        chatNpc(quiz, "I came across this $noun. Did you lose it by any chance?")
        access.invAddOrDrop(objRepo, clue)
        objbox(clue, "Veos has given you a $noun.")
        chatPlayer(happy, "I did, thanks Veos.")
        chatNpc(neutral, "Not to worry. Just try to be careful with it.")
        return true
    }

    private suspend fun Dialogue.deliverCasket() {
        chatNpc(happy, "Hello there.")
        chatPlayer(happy, "Hello Veos.")
        chatNpc(quiz, "How's the treasure hunt going?")
        if (player.inv.count(CASKET) == 0) {
            chatPlayer(sad, "I found the treasure, but I don't seem to have it with me.")
            chatNpc(
                neutral,
                "Then you'd best go back to where you found it. Bring it to me once you have it.",
            )
            return
        }
        chatPlayer(happy, "I found the treasure!")
        chatNpc(happy, "Excellent. I'll take it off your hands now.")
        if (!hasRewardSpace(freedSlots = 1)) {
            chatNpc(
                neutral,
                "Before I do, you'll need to make some room in your inventory so I can give you " +
                    "your reward.",
            )
            return
        }
        if (access.invDel(access.inv, CASKET).failure) {
            return
        }
        with(xMarks) { access.setStage(STAGE_DELIVERED) }
        objbox(CASKET, "You give Veos the Ancient Casket.")
        rewardConversation()
    }

    private suspend fun Dialogue.rewardConversation() {
        if (!checkRewardSpace()) return
        chatNpc(
            happy,
            "Brilliant. This is just what I was looking for. Thank you so much for your help.",
        )
        chatPlayer(quiz, "No problem. So what is this treasure anyway?")
        chatNpc(
            shifty,
            "Oh err... nothing important. Just something that might be of use to me back in " +
                "Great Kourend.",
        )
        chatPlayer(confused, "If you say so...")
        chatNpc(happy, "Anyway, as promised, a reward for you.")
        val giveScrollBox = !player.owns(SCROLL_BOX)
        val rewards = buildList {
            add(InvObj(LAMP))
            if (giveScrollBox) add(InvObj(SCROLL_BOX))
            add(InvObj("obj.coins", COIN_REWARD))
        }
        val completed =
            quest.completeQuest(access, rewards) {
                player.scrollBoxGiven = giveScrollBox
                player.coinsGiven = true
            }
        if (!completed) {
            rewardSpaceRefusal()
            return
        }
        xMarks.syncVeos(player)
        val veos = checkNotNull(npc)
        access.afterQuestScroll { startDialogue(veos) { farewell() } }
    }

    private suspend fun Dialogue.farewell() {
        chatNpc(
            happy,
            "Anyway, I'd best be getting back to Great Kourend. I'm sure I'll be back here " +
                "before long though, there's always more treasure to be found.",
        )
        chatNpc(
            happy,
            "If you ever fancy visiting the kingdom, come find me here. I'm more than happy to " +
                "take you there. Consider it an extra thank you for your help.",
        )
        chatPlayer(happy, "Sounds great, thanks Veos.")
    }

    private suspend fun Dialogue.checkRewardSpace(): Boolean {
        if (hasRewardSpace(freedSlots = 0)) return true
        rewardSpaceRefusal()
        return false
    }

    private suspend fun Dialogue.rewardSpaceRefusal() {
        chatNpc(
            neutral,
            "I've got your reward here, but you'll need to make some room in your inventory " +
                "first.",
        )
    }

    private suspend fun Dialogue.reclaimRewards(): Boolean {
        val lamp = !player.lampUsed && !player.owns(LAMP)
        val scrollBox = !player.scrollBoxGiven && !player.owns(SCROLL_BOX)
        if (!lamp && !scrollBox) {
            return false
        }
        if (player.inv.freeSpace() == 0) {
            chatNpc(
                neutral,
                "I've got something of yours here. Make some room in your inventory and I'll " +
                    "hand it over.",
            )
            return true
        }
        chatNpc(happy, "Ah, ${player.displayName}! I've got something here for you.")
        val obj = if (lamp) LAMP else SCROLL_BOX
        if (!lamp) {
            player.scrollBoxGiven = true
        }
        access.invAdd(access.inv, obj)
        objbox(obj, "Veos hands you ${if (lamp) "an antique lamp" else "a beginner scroll box"}.")
        return true
    }

    private fun Dialogue.hasRewardSpace(freedSlots: Int): Boolean {
        val coins = player.inv.count("obj.coins")
        if (coins > Int.MAX_VALUE - COIN_REWARD) return false
        var needed = 1
        if (coins == 0) needed++
        if (!player.owns(SCROLL_BOX)) needed++
        return player.inv.freeSpace() + freedSlots >= needed
    }
}
