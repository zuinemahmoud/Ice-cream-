package com.example.ui.screens

import android.app.Activity
import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.LinearLayout
import android.widget.Toast
import com.example.data.local.EngineSource
import com.example.ui.IceController
import com.example.ui.components.IceUiKit
import com.example.ui.theme.IcePalette

object ChatAndHistoryViews {

    private var draftPrompt = ""
    private var sessionSystemPrompt: String? = null
    private var historyQuery = ""

    fun buildChat(
        activity: Activity,
        palette: IcePalette,
        ice: IceController,
        onRequestVoiceInput: (onText: (String) -> Unit) -> Unit
    ): View {
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val p = IceUiKit.dp(activity, 14)
            setPadding(p, p, p, p)
        }

        val isGen = ice.isGenerating.value
        val messages = ice.activeMessages.value
        val notice = ice.chatNotice.value
        val fallback = ice.pendingFallback.value
        val localOffer = ice.pendingLocalOffer.value
        val ttsState = ice.ttsManager.state.value
        val sttState = ice.sttManager.state.value
        val lastEngine = ice.lastUsedEngine.value
        val mem = ice.memorySnapshot.value

        // Top Bar
        val topCard = IceUiKit.card(activity, palette, elevated = false).apply {
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                val infoCol = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    addView(IceUiKit.titleText(activity, "Chat IA Hybride", palette, 16.5f))
                    addView(IceUiKit.bodyText(activity, "Moteur actif : ${lastEngine.badge} · RAM libre : ${mem.availableRamMb} Mo", palette, muted = true, sp = 12f))
                }
                addView(infoCol)
                addView(IceUiKit.outlinedButton(activity, "Prompt", palette) {
                    showSystemPromptDialog(activity, palette, ice)
                })
                addView(IceUiKit.hSpace(activity, 6))
                addView(IceUiKit.primaryButton(activity, "+ Chat", palette, testTag = "chat_new_button") {
                    ice.startNewChat(sessionSystemPrompt ?: ice.settings.value.defaultSystemPrompt)
                })
            }
            addView(row)
        }
        root.addView(topCard)
        root.addView(IceUiKit.space(activity, 8))

        if (!notice.isNullOrBlank()) {
            root.addView(IceUiKit.card(activity, palette, elevated = true).apply {
                val r = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    addView(IceUiKit.bodyText(activity, notice, palette, sp = 13f).apply {
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    addView(IceUiKit.outlinedButton(activity, "OK", palette) { ice.clearChatNotice() })
                }
                addView(r)
            })
            root.addView(IceUiKit.space(activity, 8))
        }

        // Intelligent Fallback Consent Card
        if (fallback != null) {
            root.addView(IceUiKit.card(activity, palette, elevated = true).apply {
                addView(IceUiKit.titleText(activity, "Consentement de basculement requis", palette, 15f))
                addView(IceUiKit.space(activity, 4))
                addView(IceUiKit.bodyText(activity, "Échec sur ${fallback.failedProviderName} : ${fallback.failureReason}", palette, muted = true, sp = 13f))
                addView(IceUiKit.space(activity, 4))
                addView(IceUiKit.bodyText(activity, "Basculer vers « ${fallback.nextProvider.name} » (${fallback.nextSource.badge}) ?", palette, sp = 13.5f))
                addView(IceUiKit.space(activity, 8))
                val r = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    addView(IceUiKit.primaryButton(activity, "Autoriser ${fallback.nextSource.badge}", palette, testTag = "fallback_approve_btn") {
                        ice.approveProviderFallback()
                    }.apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
                    addView(IceUiKit.hSpace(activity, 8))
                    addView(IceUiKit.outlinedButton(activity, "Refuser", palette, accentColor = palette.error) {
                        ice.declineProviderFallback()
                    })
                }
                addView(r)
            })
            root.addView(IceUiKit.space(activity, 8))
        }

        // Local Offer Card
        if (localOffer != null) {
            root.addView(IceUiKit.card(activity, palette, elevated = true).apply {
                addView(IceUiKit.titleText(activity, "Basculer vers les utilitaires locaux ?", palette, 15f))
                addView(IceUiKit.space(activity, 4))
                addView(IceUiKit.bodyText(activity, "${localOffer.reason}\n${localOffer.errorDetails}".trim(), palette, muted = true, sp = 12.5f))
                addView(IceUiKit.space(activity, 8))
                val r = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    addView(IceUiKit.primaryButton(activity, "Réponse locale", palette, fillColor = palette.localAccent) {
                        ice.acceptLocalFallback()
                    }.apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
                    addView(IceUiKit.hSpace(activity, 8))
                    addView(IceUiKit.outlinedButton(activity, "Annuler", palette) {
                        ice.declineLocalFallback()
                    })
                }
                addView(r)
            })
            root.addView(IceUiKit.space(activity, 8))
        }

        // Messages
        if (messages.isEmpty()) {
            root.addView(IceUiKit.card(activity, palette).apply {
                addView(IceUiKit.titleText(activity, "Prêt à répondre", palette, 15f))
                addView(IceUiKit.space(activity, 4))
                addView(
                    IceUiKit.bodyText(
                        activity,
                        "Posez une question ci-dessous ou dictez avec le bouton Micro (STT). Le routeur choisira Cloud, Secours (avec accord) ou Utilitaires locaux selon vos réglages.",
                        palette,
                        muted = true,
                        sp = 13f
                    )
                )
            })
            root.addView(IceUiKit.space(activity, 8))
        } else {
            messages.forEach { msg ->
                val isUser = msg.role == "user"
                val src = runCatching { EngineSource.valueOf(msg.engineSource) }.getOrDefault(EngineSource.SYSTEM)
                val card = IceUiKit.card(activity, palette, elevated = isUser).apply {
                    val hdr = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        val who = if (isUser) "Vous" else msg.providerName.ifBlank { "Assistant" }
                        addView(IceUiKit.titleText(activity, who, palette, 13.5f).apply {
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        })
                        if (!isUser) {
                            addView(IceUiKit.engineBadge(activity, src, palette))
                            if (msg.latencyMs > 0) {
                                addView(IceUiKit.hSpace(activity, 6))
                                addView(IceUiKit.bodyText(activity, "${msg.latencyMs} ms", palette, muted = true, sp = 11.5f))
                            }
                        }
                    }
                    addView(hdr)
                    addView(IceUiKit.space(activity, 6))
                    addView(
                        IceUiKit.bodyText(
                            activity,
                            msg.content,
                            palette.copy(onBackground = if (msg.isError) palette.error else palette.onBackground),
                            sp = 14f
                        )
                    )
                    addView(IceUiKit.space(activity, 6))
                    val actions = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        val isThisSpeaking = ttsState.isSpeaking && ttsState.activeId == "msg_${msg.id}"
                        addView(IceUiKit.outlinedButton(activity, if (isThisSpeaking) "⏹ Stop TTS" else "🔊 Écouter", palette) {
                            if (isThisSpeaking) ice.stopTts() else ice.speakText(msg.content, "msg_${msg.id}")
                        })
                        addView(IceUiKit.hSpace(activity, 6))
                        addView(IceUiKit.outlinedButton(activity, "Copier", palette) {
                            val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("Message ICE AI", msg.content))
                            Toast.makeText(activity, "Message copié", Toast.LENGTH_SHORT).show()
                        })
                    }
                    addView(actions)
                }
                root.addView(card)
                root.addView(IceUiKit.space(activity, 8))
            }
        }

        // Composer Card
        val composer = IceUiKit.card(activity, palette, elevated = true).apply {
            val input = IceUiKit.editText(
                activity,
                draftPrompt,
                if (sttState.isListening) "Écoute en cours… ${sttState.partialText}" else "Écrivez votre message ici…",
                palette,
                singleLine = false
            )
            addView(input)
            addView(IceUiKit.space(activity, 8))

            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                addView(
                    IceUiKit.outlinedButton(
                        activity,
                        if (sttState.isListening) "⏹ Micro" else "🎤 Dicter",
                        palette,
                        accentColor = if (sttState.isListening) palette.error else palette.primary,
                        testTag = "chat_stt_button"
                    ) {
                        if (sttState.isListening) {
                            ice.sttManager.stopListening()
                        } else {
                            onRequestVoiceInput { spoken ->
                                val combined = (input.text.toString().trim() + " " + spoken).trim()
                                draftPrompt = combined
                                input.setText(combined)
                            }
                        }
                    }
                )
                addView(IceUiKit.hSpace(activity, 8))
                if (isGen) {
                    addView(
                        IceUiKit.primaryButton(activity, "⏹ Arrêter", palette, fillColor = palette.error, testTag = "chat_stop_button") {
                            ice.stopGeneration()
                        }.apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
                    )
                } else {
                    addView(
                        IceUiKit.primaryButton(activity, "Envoyer ➤", palette, testTag = "chat_send_button") {
                            val txt = input.text.toString().trim()
                            if (txt.isNotEmpty()) {
                                draftPrompt = ""
                                input.setText("")
                                ice.sendChatMessage(txt, sessionSystemPrompt)
                            }
                        }.apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
                    )
                }
            }
            addView(row)
        }
        root.addView(composer)
        return root
    }

    fun buildHistory(
        activity: Activity,
        palette: IcePalette,
        ice: IceController
    ): View {
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val p = IceUiKit.dp(activity, 14)
            setPadding(p, p, p, p)
        }

        val conversations = ice.conversations.value

        val topCard = IceUiKit.card(activity, palette).apply {
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(IceUiKit.titleText(activity, "Historique (${conversations.size})", palette, 17f).apply {
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                if (conversations.isNotEmpty()) {
                    addView(IceUiKit.outlinedButton(activity, "Tout effacer", palette, accentColor = palette.error) {
                        ice.clearAllHistory()
                    })
                }
            }
            addView(row)
            addView(IceUiKit.space(activity, 6))
            val searchEdit = IceUiKit.editText(activity, historyQuery, "Rechercher dans les conversations…", palette)
            addView(searchEdit)
            addView(IceUiKit.space(activity, 6))
            addView(IceUiKit.outlinedButton(activity, "Filtrer l'historique", palette) {
                historyQuery = searchEdit.text.toString()
                ice.updateHistorySearch(historyQuery)
            })
        }
        root.addView(topCard)
        root.addView(IceUiKit.space(activity, 8))

        if (conversations.isEmpty()) {
            root.addView(IceUiKit.card(activity, palette).apply {
                addView(IceUiKit.bodyText(activity, "Aucune conversation enregistrée pour le moment.", palette, muted = true))
            })
        } else {
            conversations.forEach { conv ->
                val src = runCatching { EngineSource.valueOf(conv.lastEngineUsed) }.getOrDefault(EngineSource.LOCAL)
                val card = IceUiKit.card(activity, palette).apply {
                    val top = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        val col = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                            addView(IceUiKit.titleText(activity, conv.title, palette, 14.5f))
                            addView(IceUiKit.bodyText(activity, "${conv.messageCount} messages · ${conv.moduleType}", palette, muted = true, sp = 12f))
                        }
                        addView(col)
                        addView(IceUiKit.engineBadge(activity, src, palette))
                    }
                    addView(top)
                    addView(IceUiKit.space(activity, 8))
                    val row = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        addView(IceUiKit.primaryButton(activity, "Ouvrir", palette) {
                            ice.openConversation(conv.id)
                        }.apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
                        addView(IceUiKit.hSpace(activity, 8))
                        addView(IceUiKit.outlinedButton(activity, "Supprimer", palette, accentColor = palette.error) {
                            ice.deleteConversation(conv.id)
                        })
                    }
                    addView(row)
                }
                root.addView(card)
                root.addView(IceUiKit.space(activity, 8))
            }
        }
        return root
    }

    private fun showSystemPromptDialog(activity: Activity, palette: IcePalette, ice: IceController) {
        val dialog = Dialog(activity).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            window?.setBackgroundDrawable(ColorDrawable(0))
        }
        val box = IceUiKit.card(activity, palette).apply {
            addView(IceUiKit.titleText(activity, "Prompt système de cette session", palette, 16f))
            addView(IceUiKit.space(activity, 6))
            val edit = IceUiKit.editText(
                activity,
                sessionSystemPrompt ?: ice.settings.value.defaultSystemPrompt,
                "Instructions système…",
                palette,
                singleLine = false
            )
            addView(edit)
            addView(IceUiKit.space(activity, 8))
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                addView(IceUiKit.outlinedButton(activity, "Annuler", palette) { dialog.dismiss() })
                addView(IceUiKit.hSpace(activity, 8))
                addView(IceUiKit.primaryButton(activity, "Appliquer", palette) {
                    sessionSystemPrompt = edit.text.toString().trim().takeIf { it.isNotEmpty() }
                    dialog.dismiss()
                    Toast.makeText(activity, "Prompt session mis à jour", Toast.LENGTH_SHORT).show()
                }.apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
            }
            addView(row)
        }
        dialog.setContentView(box)
        val w = (activity.resources.displayMetrics.widthPixels * 0.9f).toInt().coerceAtMost(IceUiKit.dp(activity, 520))
        dialog.window?.setLayout(w, ViewGroup.LayoutParams.WRAP_CONTENT)
        dialog.show()
    }
}
