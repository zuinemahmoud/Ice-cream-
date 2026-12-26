package com.example.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Toast
import com.example.R
import com.example.engine.RoutingMode
import com.example.engine.VoiceLang
import com.example.ui.IceController
import com.example.ui.components.IceUiKit
import com.example.ui.theme.IcePalette

object LocalModulesDiagSettingsViews {

    private var translatorInput = ""
    private var translatorSrc = "Français"
    private var translatorDst = "Arabe"
    private var writingInput = ""
    private var writingAction = "Résumé"
    private var offlineQuery = ""

    fun buildLocalEngine(activity: Activity, palette: IcePalette, ice: IceController): View {
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val p = IceUiKit.dp(activity, 14)
            setPadding(p, p, p, p)
        }
        val mem = ice.memorySnapshot.value

        // Artwork + Runtime Card
        root.addView(IceUiKit.card(activity, palette).apply {
            val artFrame = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, IceUiKit.dp(activity, 110))
                addView(
                    IceUiKit.loadLowRamImage(activity, R.drawable.img_local_engine_art_1798094441359, 360, 120).apply {
                        contentDescription = "Illustration moteur local"
                        layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    }
                )
            }
            addView(artFrame)
            addView(IceUiKit.space(activity, 8))
            addView(IceUiKit.titleText(activity, "Moteur Local & Compatibilité GT-P7500", palette, 16f))
            addView(IceUiKit.space(activity, 4))
            addView(IceUiKit.bodyText(activity, ice.localEngine.runtimeStatus, palette, sp = 13f))
            addView(IceUiKit.space(activity, 4))
            addView(IceUiKit.bodyText(activity, ice.localEngine.backendCompatibilityNote(mem), palette, muted = true, sp = 12.5f))
            addView(IceUiKit.space(activity, 8))
            addView(IceUiKit.outlinedButton(activity, "Libérer RAM maintenant (${mem.availableRamMb} Mo libres)", palette) {
                ice.triggerMemoryCleanup()
            })
        })
        root.addView(IceUiKit.space(activity, 10))

        ice.localEngine.microLlmCatalog.forEach { spec ->
            root.addView(IceUiKit.card(activity, palette).apply {
                val top = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    addView(IceUiKit.titleText(activity, spec.name, palette, 14.5f).apply {
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    addView(
                        IceUiKit.badge(
                            activity,
                            "~${spec.estimatedRamMb} Mo RAM",
                            if (spec.estimatedRamMb > 90) palette.errorContainer else palette.secondaryContainer,
                            if (spec.estimatedRamMb > 90) palette.onErrorContainer else palette.onSecondaryContainer
                        )
                    )
                }
                addView(top)
                addView(IceUiKit.bodyText(activity, "${spec.category} · ${spec.quantization} · Disque ~${spec.diskSizeMb} Mo", palette, muted = true, sp = 12f))
                addView(IceUiKit.space(activity, 4))
                addView(IceUiKit.bodyText(activity, "Tegra 2 (GT-P7500) : ${spec.tegra2Verdict}", palette, sp = 12.5f))
                addView(IceUiKit.bodyText(activity, "ARMv7 NEON / moderne : ${spec.modernArmVerdict}", palette, muted = true, sp = 12f))
            })
            root.addView(IceUiKit.space(activity, 8))
        }
        return root
    }

    fun buildModules(activity: Activity, palette: IcePalette, ice: IceController): View {
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val p = IceUiKit.dp(activity, 14)
            setPadding(p, p, p, p)
        }
        val tState = ice.translatorState.value
        val wState = ice.writingState.value

        // Translator Card
        root.addView(IceUiKit.card(activity, palette).apply {
            addView(IceUiKit.titleText(activity, "Traducteur FR ↔ AR ↔ EN", palette, 15.5f))
            addView(IceUiKit.space(activity, 6))
            val pairRow = HorizontalScrollView(activity).apply { isHorizontalScrollBarEnabled = false }
            val inner = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
            listOf(
                Triple("FR → AR", "Français", "Arabe"),
                Triple("AR → FR", "Arabe", "Français"),
                Triple("FR → EN", "Français", "Anglais"),
                Triple("EN → FR", "Anglais", "Français")
            ).forEach { (lbl, src, dst) ->
                inner.addView(IceUiKit.chipButton(activity, lbl, translatorSrc == src && translatorDst == dst, palette) {
                    translatorSrc = src; translatorDst = dst
                    ice.translatorState.set(ice.translatorState.value)
                })
                inner.addView(IceUiKit.hSpace(activity, 6))
            }
            pairRow.addView(inner)
            addView(pairRow)
            addView(IceUiKit.space(activity, 6))
            val tInput = IceUiKit.editText(activity, translatorInput, "Texte à traduire…", palette, singleLine = false)
            addView(tInput)
            addView(IceUiKit.space(activity, 6))
            addView(IceUiKit.primaryButton(activity, if (tState.isRunning) "Traduction…" else "Traduire ($translatorSrc → $translatorDst)", palette) {
                translatorInput = tInput.text.toString()
                ice.runTranslation(translatorInput, translatorSrc, translatorDst)
            })
            if (tState.resultText.isNotBlank()) {
                addView(IceUiKit.space(activity, 8))
                addView(IceUiKit.bodyText(activity, tState.modelInfo, palette, muted = true, sp = 11.5f))
                addView(IceUiKit.bodyText(activity, tState.resultText, palette, sp = 14f))
                addView(IceUiKit.space(activity, 4))
                addView(IceUiKit.outlinedButton(activity, "🔊 Écouter traduction", palette) {
                    ice.speakText(tState.resultText, "mod_tr")
                })
            }
        })
        root.addView(IceUiKit.space(activity, 10))

        // Writing Assistant Card
        root.addView(IceUiKit.card(activity, palette).apply {
            addView(IceUiKit.titleText(activity, "Assistant Rédaction / Résumé", palette, 15.5f))
            addView(IceUiKit.space(activity, 6))
            val aRow = HorizontalScrollView(activity).apply { isHorizontalScrollBarEnabled = false }
            val aInner = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
            listOf("Résumé", "Correction", "Reformulation", "Rédaction", "Explication").forEach { act ->
                aInner.addView(IceUiKit.chipButton(activity, act, writingAction == act, palette) {
                    writingAction = act
                    ice.writingState.set(ice.writingState.value)
                })
                aInner.addView(IceUiKit.hSpace(activity, 6))
            }
            aRow.addView(aInner)
            addView(aRow)
            addView(IceUiKit.space(activity, 6))
            val wInput = IceUiKit.editText(activity, writingInput, "Texte ou notes à traiter…", palette, singleLine = false)
            addView(wInput)
            addView(IceUiKit.space(activity, 6))
            addView(IceUiKit.primaryButton(activity, if (wState.isRunning) "Traitement…" else "Exécuter ($writingAction)", palette) {
                writingInput = wInput.text.toString()
                ice.runWritingAssistant(writingInput, writingAction)
            })
            if (wState.resultText.isNotBlank()) {
                addView(IceUiKit.space(activity, 8))
                addView(IceUiKit.bodyText(activity, wState.modelInfo, palette, muted = true, sp = 11.5f))
                addView(IceUiKit.bodyText(activity, wState.resultText, palette, sp = 13.5f))
            }
        })
        root.addView(IceUiKit.space(activity, 10))

        // Offline Search Card
        root.addView(IceUiKit.card(activity, palette).apply {
            addView(IceUiKit.titleText(activity, "Recherche rapide dans l'historique SQLite", palette, 15.5f))
            addView(IceUiKit.space(activity, 6))
            val oInput = IceUiKit.editText(activity, offlineQuery, "Mot-clé hors ligne…", palette)
            addView(oInput)
            addView(IceUiKit.space(activity, 6))
            addView(IceUiKit.outlinedButton(activity, "Rechercher hors ligne", palette) {
                offlineQuery = oInput.text.toString()
                ice.searchOfflineHistory(offlineQuery)
            })
            ice.offlineSearchResults.value.forEach { msg ->
                addView(IceUiKit.divider(activity, palette))
                addView(IceUiKit.bodyText(activity, "[${msg.role}] ${msg.content.take(200)}", palette, sp = 13f))
            }
        })

        return root
    }

    fun buildDiagnostic(activity: Activity, palette: IcePalette, ice: IceController): View {
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val p = IceUiKit.dp(activity, 14)
            setPadding(p, p, p, p)
        }
        val running = ice.isRunningDiagnostic.value
        val report = ice.diagnosticReport.value

        root.addView(IceUiKit.card(activity, palette).apply {
            addView(IceUiKit.titleText(activity, "Diagnostic Matériel, Réseau & TLS", palette, 16.5f))
            addView(IceUiKit.bodyText(activity, "Vérifie CPU, version Android (4.0.1–4.0.4), RAM disponible, DNS, TLS et fournisseurs Cloud sans exposer vos clés.", palette, muted = true, sp = 12.5f))
            addView(IceUiKit.space(activity, 8))
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                addView(IceUiKit.primaryButton(activity, if (running) "Analyse en cours…" else "Lancer le diagnostic", palette) {
                    ice.runDiagnostics()
                }.apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
                if (report != null) {
                    addView(IceUiKit.hSpace(activity, 6))
                    addView(IceUiKit.outlinedButton(activity, "Copier", palette) {
                        val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Diagnostic ICE AI", report.plainTextReport))
                        Toast.makeText(activity, "Rapport copié", Toast.LENGTH_SHORT).show()
                    })
                    addView(IceUiKit.hSpace(activity, 6))
                    addView(IceUiKit.outlinedButton(activity, "Partager", palette) {
                        val i = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, report.plainTextReport)
                        }
                        runCatching { activity.startActivity(Intent.createChooser(i, "Exporter le rapport")) }
                    })
                }
            }
            addView(row)
        })
        root.addView(IceUiKit.space(activity, 8))

        report?.items?.forEach { item ->
            root.addView(IceUiKit.card(activity, palette).apply {
                val top = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    addView(IceUiKit.titleText(activity, "${item.category} · ${item.title}", palette, 14f).apply {
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    addView(
                        IceUiKit.badge(
                            activity,
                            if (item.ok) "OK" else "ALERTE",
                            if (item.ok) palette.secondaryContainer else palette.errorContainer,
                            if (item.ok) palette.onSecondaryContainer else palette.onErrorContainer
                        )
                    )
                }
                addView(top)
                addView(IceUiKit.bodyText(activity, item.value, palette, sp = 13.5f))
                if (item.detail.isNotBlank()) {
                    addView(IceUiKit.bodyText(activity, item.detail, palette, muted = true, sp = 12f))
                }
            })
            root.addView(IceUiKit.space(activity, 6))
        }

        return root
    }

    fun buildSettings(activity: Activity, palette: IcePalette, ice: IceController): View {
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val p = IceUiKit.dp(activity, 14)
            setPadding(p, p, p, p)
        }
        val s = ice.settings.value

        // Themes
        root.addView(IceUiKit.card(activity, palette).apply {
            addView(IceUiKit.titleText(activity, "Apparence & Thèmes (${s.themeMode.label})", palette, 15.5f))
            addView(IceUiKit.space(activity, 6))
            addView(IceUiKit.themeSwatchesRow(activity, s.themeMode, palette) { ice.updateThemeMode(it) })
        })
        root.addView(IceUiKit.space(activity, 8))

        // Routing & Memory
        root.addView(IceUiKit.card(activity, palette).apply {
            addView(IceUiKit.titleText(activity, "Routage IA & Mémoire 500 Mo RAM", palette, 15.5f))
            addView(IceUiKit.space(activity, 6))
            val rRow = HorizontalScrollView(activity).apply { isHorizontalScrollBarEnabled = false }
            val rInner = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
            RoutingMode.entries.forEach { m ->
                rInner.addView(IceUiKit.chipButton(activity, m.label, m == s.routingMode, palette) {
                    ice.updateRoutingMode(m)
                })
                rInner.addView(IceUiKit.hSpace(activity, 6))
            }
            rRow.addView(rInner)
            addView(rRow)
            addView(IceUiKit.space(activity, 6))
            addView(IceUiKit.switchRow(activity, "Demander accord avant secours", "Prévient les bascules silencieuses", s.requireFallbackConsent, palette) {
                ice.updateRequireFallbackConsent(it)
            })
            addView(IceUiKit.switchRow(activity, "Utilitaires locaux hors ligne", "Analyse, lexique FR/AR/EN et historique", s.localEngineEnabled, palette) {
                ice.updateLocalEngineEnabled(it)
            })
            addView(IceUiKit.switchRow(activity, "Mode Mémoire Basse (500 Mo RAM)", "Limite le contexte et les listes affichées", s.lowMemoryMode, palette) {
                ice.updateLowMemoryMode(it)
            })
            addView(IceUiKit.space(activity, 6))
            val histLbl = IceUiKit.bodyText(activity, "Messages envoyés au contexte : ${s.maxHistoryMessages}", palette, sp = 13.5f)
            addView(histLbl)
            addView(SeekBar(activity).apply {
                max = 16 // 4..20
                progress = (s.maxHistoryMessages - 4).coerceIn(0, 16)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                        val v = 4 + p
                        histLbl.text = "Messages envoyés au contexte : $v"
                        if (fromUser) ice.updateMaxHistoryMessages(v)
                    }
                    override fun onStartTrackingTouch(sb: SeekBar?) {}
                    override fun onStopTrackingTouch(sb: SeekBar?) {}
                })
            })
        })
        root.addView(IceUiKit.space(activity, 8))

        // TTS / STT
        root.addView(IceUiKit.card(activity, palette).apply {
            addView(IceUiKit.titleText(activity, "Voix : Synthèse (TTS) & Dictée (STT)", palette, 15.5f))
            addView(IceUiKit.space(activity, 6))
            addView(IceUiKit.bodyText(activity, "Langue TTS :", palette, muted = true, sp = 12.5f))
            val ttsRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
            VoiceLang.entries.forEach { lang ->
                ttsRow.addView(IceUiKit.chipButton(activity, lang.label, lang == s.ttsLanguage, palette) {
                    ice.updateTtsLanguage(lang)
                })
                ttsRow.addView(IceUiKit.hSpace(activity, 6))
            }
            addView(ttsRow)
            addView(IceUiKit.space(activity, 6))
            val rateLbl = IceUiKit.bodyText(activity, "Vitesse voix TTS : ${String.format("%.2fx", s.ttsRate)}", palette, sp = 13f)
            addView(rateLbl)
            addView(SeekBar(activity).apply {
                max = 14 // 0.6..2.0 step 0.1
                progress = ((s.ttsRate - 0.6f) * 10f).toInt().coerceIn(0, 14)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                        val rate = 0.6f + p * 0.1f
                        rateLbl.text = "Vitesse voix TTS : ${String.format("%.2fx", rate)}"
                        if (fromUser) ice.updateTtsRate(rate)
                    }
                    override fun onStartTrackingTouch(sb: SeekBar?) {}
                    override fun onStopTrackingTouch(sb: SeekBar?) {}
                })
            })
            addView(IceUiKit.space(activity, 6))
            addView(IceUiKit.bodyText(activity, "Langue dictée Micro (STT) :", palette, muted = true, sp = 12.5f))
            val sttRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
            listOf(VoiceLang.FR, VoiceLang.AR, VoiceLang.EN).forEach { lang ->
                sttRow.addView(IceUiKit.chipButton(activity, lang.label, lang == s.sttLanguage, palette) {
                    ice.updateSttLanguage(lang)
                })
                sttRow.addView(IceUiKit.hSpace(activity, 6))
            }
            addView(sttRow)
        })
        root.addView(IceUiKit.space(activity, 8))

        // Default System Prompt & Security Notice
        root.addView(IceUiKit.card(activity, palette).apply {
            addView(IceUiKit.titleText(activity, "Prompt système par défaut", palette, 15f))
            addView(IceUiKit.space(activity, 6))
            val pEdit = IceUiKit.editText(activity, s.defaultSystemPrompt, "Prompt système…", palette, singleLine = false)
            addView(pEdit)
            addView(IceUiKit.space(activity, 6))
            addView(IceUiKit.primaryButton(activity, "Sauvegarder le prompt", palette) {
                ice.updateDefaultSystemPrompt(pEdit.text.toString())
                Toast.makeText(activity, "Prompt sauvegardé", Toast.LENGTH_SHORT).show()
            })
        })
        root.addView(IceUiKit.space(activity, 8))

        root.addView(IceUiKit.card(activity, palette, elevated = true).apply {
            addView(IceUiKit.titleText(activity, activity.getString(R.string.security_warning_title), palette, 14.5f))
            addView(IceUiKit.space(activity, 4))
            addView(IceUiKit.bodyText(activity, activity.getString(R.string.security_warning_body), palette, muted = true, sp = 12.5f))
        })

        return root
    }
}
