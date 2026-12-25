package com.example.game

/**
 * Bilingual localization table (Spanish default per user spec, English toggleable in Options).
 */
class GameStrings(private val lang: String) {
    private val es get() = lang != "en"

    val appTitle = "P.T. 2D"
    val appSubtitle = if (es) "PLAYABLE TEASER" else "PLAYABLE TEASER"
    val tapToStart = if (es) "TOCA PARA INICIAR" else "TAP TO START"
    val continueLoop = if (es) "CONTINUAR BUCLE" else "CONTINUE LOOP"
    val warningPhotoTitle = if (es) "AVISO DE FOTOSENSIBILIDAD" else "PHOTOSENSITIVITY WARNING"
    val warningPhotoBody = if (es) {
        "Contiene luces intermitentes, oscuridad intensa y efectos de estática. Se recomienda jugar con audífonos."
    } else {
        "Contains flickering lights, deep darkness, and static flashes. Headphones are strongly recommended."
    }
    val headphonesBadge = if (es) "AUDÍFONOS RECOMENDADOS" else "HEADPHONES RECOMMENDED"

    // HUD labels
    val hudSprint = if (es) "Correr" else "Sprint"
    val hudFlashlight = if (es) "Linterna" else "Light"
    val hudFocus = if (es) "Foco" else "Focus"
    val hudInteract = if (es) "Investigar" else "Inspect"
    val hudCrouch = if (es) "Agacharse" else "Crouch"
    val hudBreath = if (es) "Aire / Mic" else "Breath / Mic"
    val hudSilentActive = if (es) "SILENCIO" else "SILENT"
    val hudMicOk = "MIC: OK"
    val hudMicFallback = if (es) "MIC: BOTÓN" else "MIC: BTN"
    val hudMicOff = "MIC: OFF"
    val hudGamepad = if (es) "MANDO" else "PAD"

    fun loopLabel(loopIndex: Int): String {
        return when (loopIndex) {
            0 -> if (es) "Bucle 00" else "Loop 00"
            1 -> if (es) "Bucle 01" else "Loop 01"
            2 -> if (es) "Bucle 02" else "Loop 02"
            3 -> if (es) "Bucle 03" else "Loop 03"
            else -> if (es) "Bucle Final" else "Final Loop"
        }
    }

    fun propPrompt(prop: PropType): String = when (prop) {
        PropType.SPAWN_DOOR -> if (es) "Puerta cerrada" else "Locked door"
        PropType.WINDOW -> if (es) "Mirar ventana" else "Check window"
        PropType.RADIO -> if (es) "Escuchar radio" else "Listen to radio"
        PropType.CLOCK -> if (es) "Ver reloj" else "Check clock"
        PropType.PAPER_BAG -> if (es) "Inspeccionar bolsa" else "Inspect bag"
        PropType.PORTRAIT -> if (es) "Examinar retrato" else "Examine portrait"
        PropType.PHONE -> if (es) "Contestar teléfono" else "Answer phone"
        PropType.CRIB -> if (es) "Revisar cuna" else "Check crib"
        PropType.BATHROOM -> if (es) "Entrar al baño" else "Inspect bathroom"
        PropType.EXIT_DOOR -> if (es) "Abrir puerta final" else "Open exit door"
    }

    // Loop intro subtitles
    fun loopIntro(loopIndex: Int): String = when (loopIndex) {
        0 -> if (es) "Bucle 00 — Revisa la radio o avanza por el pasillo..." else "Loop 00 — Check the radio or walk down the hall..."
        1 -> if (es) "Bucle 01 — Algo en la pared no estaba así..." else "Loop 01 — Something on the wall has changed..."
        2 -> if (es) "Bucle 02 — Al llegar al codo, mantén el silencio..." else "Loop 02 — At the corner, hold your breath in silence..."
        3 -> if (es) "Bucle 03 — La puerta del fondo está entreabierta..." else "Loop 03 — The far door stands slightly ajar..."
        else -> if (es) "Bucle Final — Contesta el teléfono, revisa el baño y sal." else "Final Loop — Answer the phone, inspect the bath, then leave."
    }

    // Narrative radio & phone events
    val radioLoop0 = if (es) {
        "[RADIO] «…las 23:59. La lluvia no se detiene. Un padre fue hallado junto a la radio diciendo que el pasillo no terminaba…»"
    } else {
        "[RADIO] \"...11:59 PM. The rain won't stop. A father stood beside the radio, insisting the hallway never ended...\""
    }
    val radioLoop1 = if (es) {
        "[RADIO] «…mira el retrato roto. El reloj camina hacia atrás. No ignores el llanto detrás de la puerta.»"
    } else {
        "[RADIO] \"...look at the cracked portrait. The clock runs backward. Don't ignore the crying behind the door.\""
    }
    val radioLoop2 = if (es) {
        "[RADIO] «…no respires cuando la bombilla parpadee en verde. Si te escucha, reiniciará tu condena.»"
    } else {
        "[RADIO] \"...don't breathe when the bulb flickers green. If she hears you, she resets your sentence.\""
    }
    val radioLoop3 = if (es) {
        "[RADIO] «…esa luz roja es una trampa. Mira hacia atrás antes de creer que eres libre.»"
    } else {
        "[RADIO] \"...that red glow is a lie. Look behind you before believing you're free.\""
    }
    val radioLoopFinal = if (es) {
        "[RADIO] «2-0-4-8-6-3. Ya puedes irte. Cuando el timbre cese, cruza el umbral.»"
    } else {
        "[RADIO] \"2-0-4-8-6-3. You may leave now. When the ringing stops, cross the threshold.\""
    }

    val phoneLoop1 = if (es) {
        "[TELÉFONO] *Clic*… una respiración fría al otro lado. Luego, un susurro: «El baño está abierto»."
    } else {
        "[PHONE] *Click*... cold breathing on the line. Then a whisper: \"The bathroom is open\"."
    }
    val phoneFinal = if (es) {
        "[TELÉFONO] «Has sido elegido.» — *Se escucha el cerrojo de la puerta final ceder.*"
    } else {
        "[PHONE] \"You have been chosen.\" — *The final deadbolt clicks open.*"
    }
    val phoneDead = if (es) "Sin tono. Solo estática grave." else "No dial tone. Only low static."

    val bagSubtitle = if (es) "La bolsa de papel se mueve levemente… algo respira dentro." else "The paper bag twitches softly... something breathes inside."
    val bagHint = if (es) "«No confíes en las noticias de la radio.»" else "\"Don't trust the news on the radio.\""
    val windowSubtitle = if (es) "Lluvia negra golpeando el cristal. No hay casas al otro lado." else "Black rain hits the glass. No houses across the street."
    val clockStopped = if (es) "23:59. El péndulo se detiene cuando lo miras fijamente." else "11:59 PM. The pendulum stalls when you stare at it."
    val clockBackward = if (es) "Las agujas retroceden lentamente. Algo acecha al girar." else "The hands crawl backward. Something waits past the turn."
    val portraitNormal = if (es) "Una familia sonríe. El marco está húmedo y torcido." else "A smiling family portrait. The frame is damp and crooked."
    val portraitAltered = if (es) "El cristal está estallado. Sus ojos parecen seguir tu linterna." else "The glass is shattered. Her eyes seem to follow your beam."
    val cribSubtitle = if (es) "Una cuna vieja junto a un muñeco inmóvil. Huele a lluvia vieja." else "An old crib beside a motionless doll. It smells of stale rain."
    val bathLoop0 = if (es) "La puerta del baño solo está entreabierta. La luz azul parpadea." else "The bathroom door is barely ajar. A cold light flickers inside."
    val bathLoop1 = if (es) "El grifo gotea en el lavabo. En el espejo aparece una silueta detrás de ti." else "The faucet drips into the sink. A silhouette lingers behind you in the mirror."
    val bathLoopFinal = if (es) "El espejo deja de reflejar el pasillo… una llave fría cae al lavabo." else "The mirror stops reflecting the hall... a cold key clinks into the sink."
    val spawnDoorLocked = if (es) "Cerrada con llave. No puedes volver atrás." else "Locked tight. There is no going back."
    val exitLocked = if (es) "La puerta está bloqueada. Falta algo en este bucle." else "The door is bolted shut. Something remains undone in this loop."
    val exitSilenceWarning = if (es) "Demasiado ruido… ¡MANTÉN [AIRE] O SILENCIO!" else "Too loud... HOLD [BREATH] OR STAY SILENT!"
    val silenceHolding = if (es) "Silencio absoluto… sigue avanzando despacio." else "Dead silence... keep moving slowly."
    val stalkWarning = if (es) "¡No hagas ruido! Está detrás del codo." else "Make no sound! She's just past the corner."
    val falseExitSub = if (es) "…esta no es la salida." else "...this isn't the way out."
    val silencePassed = if (es) "Tu respiración pasó desapercibida…" else "Your breathing went unnoticed..."
    val exitOpening = if (es) "El cerrojo cede. La niebla de la mañana entra por la grieta." else "The deadbolt yields. Cold dawn mist drifts through the crack."

    // Pause / Options / Journal
    val pauseTitle = if (es) "PAUSA" else "PAUSED"
    val resume = if (es) "Reanudar" else "Resume"
    val journal = if (es) "Bitácora" else "Journal"
    val options = if (es) "Opciones" else "Options"
    val restartLoop = if (es) "Reiniciar bucle" else "Restart loop"
    val mainMenu = if (es) "Menú principal" else "Main menu"
    val close = if (es) "Cerrar" else "Close"
    val saveAndClose = if (es) "Guardar" else "Save"

    val optAudioHeader = if (es) "AUDIO Y MEZCLA" else "AUDIO MIXER"
    val optMaster = if (es) "Volumen maestro" else "Master volume"
    val optAmbient = if (es) "Ambiente / Lluvia" else "Ambient / Rain"
    val optRadio = if (es) "Radio / Voces" else "Radio / Voices"
    val optSfx = if (es) "Efectos / Latido" else "SFX / Heartbeat"

    val optDisplayHeader = if (es) "PANTALLA Y RENDIMIENTO" else "DISPLAY & PERFORMANCE"
    val optBrightness = if (es) "Brillo / Gamma" else "Brightness / Gamma"
    val optCrt = if (es) "Filtro CRT y grano" else "CRT scanlines & grain"
    val optFps = if (es) "Límite de FPS" else "FPS cap"
    val optWakeLock = if (es) "Mantener pantalla encendida" else "Keep screen awake"

    val optControlsHeader = if (es) "CONTROLES Y MICRÓFONO" else "CONTROLS & MICROPHONE"
    val optTouchOpacity = if (es) "Opacidad táctil" else "Touch opacity"
    val optTouchScale = if (es) "Tamaño botones" else "Button scale"
    val optVibration = if (es) "Vibración háptica" else "Haptic vibration"
    val optMicEnabled = if (es) "Usar micrófono real (RMS)" else "Use real microphone (RMS)"
    val optMicThreshold = if (es) "Umbral de silencio (Mic)" else "Silence threshold (Mic)"
    val optSubtitles = if (es) "Subtítulos" else "Subtitles"
    val optNoiseMeter = if (es) "Medidor visual de ruido" else "Visual noise meter"
    val optAutoHideTouch = if (es) "Ocultar táctil con mando" else "Auto-hide touch with pad"
    val optLanguage = if (es) "Idioma" else "Language"
    val optMicPermRequest = if (es) "Solicitar permiso mic" else "Request mic access"
    val optMicGranted = if (es) "Micrófono activo" else "Microphone active"
    val optMicFallbackNote = if (es) "Sin permiso: usando botón [AIRE]" else "No permission: using [BREATH] button"

    // Journal entries
    val journalTitle = if (es) "BITÁCORA DE BUCLES" else "LOOP LOG"
    fun journalEntries(maxUnlockedLoop: Int): List<JournalEntry> = listOf(
        JournalEntry(0, "j0t", "j0b", maxUnlockedLoop >= 0),
        JournalEntry(1, "j1t", "j1b", maxUnlockedLoop >= 1),
        JournalEntry(2, "j2t", "j2b", maxUnlockedLoop >= 2),
        JournalEntry(3, "j3t", "j3b", maxUnlockedLoop >= 3),
        JournalEntry(4, "j4t", "j4b", maxUnlockedLoop >= 4)
    )

    fun textForKey(key: String): String = when (key) {
        "j0t" -> if (es) "Bucle 00 — El despertar" else "Loop 00 — Awakening"
        "j0b" -> if (es) "La radio susurra estática. Avanza hasta la puerta del fondo o escúchala." else "The radio hums with static. Walk to the far door or listen."
        "j1t" -> if (es) "Bucle 01 — Alteración" else "Loop 01 — Alteration"
        "j1b" -> if (es) "El retrato cambió. El teléfono antiguo y el baño guardan la salida." else "The portrait shifted. The rotary phone and bathroom hold clues."
        "j2t" -> if (es) "Bucle 02 — Silencio" else "Loop 02 — Silence"
        "j2b" -> if (es) "Mantén [AIRE] o guarda silencio real con el micrófono al cruzar el codo." else "Hold [BREATH] or stay quiet on the mic when crossing the corner."
        "j3t" -> if (es) "Bucle 03 — Falsa salida" else "Loop 03 — False Exit"
        "j3b" -> if (es) "La luz roja del final no es liberación. Mira atrás con cuidado." else "The red light ahead isn't freedom. Look back with care."
        "j4t" -> if (es) "Bucle Final — 204863" else "Final Loop — 204863"
        "j4b" -> if (es) "Atiende el teléfono, inspecciona el baño y cruza la puerta abierta." else "Answer the phone, inspect the bathroom, and exit the hallway."
        else -> ""
    }

    // Ending
    val endingTitle = if (es) "FIN DEL BUCLE" else "LOOP BROKEN"
    val endingSubtitle = if (es) "SILENT HILLS — PROTOTIPO 2D" else "SILENT HILLS — 2D PROTOTYPE"
    val endingQuote = if (es) {
        "«Saliste a la niebla fría. La radio ya no emite ruido. Pero la calle parece repetirse…»"
    } else {
        "\"You stepped out into the cold fog. The radio fell silent. Yet the street ahead feels oddly familiar...\""
    }
    val endingUnlockedLabel = if (es) "Final desbloqueado:" else "Ending unlocked:"
    val playAgain = if (es) "Jugar de nuevo" else "Play again"
    val backToTitle = if (es) "Volver al inicio" else "Return to title"
}
