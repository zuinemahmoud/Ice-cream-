package com.example.ui.screens

import android.app.Activity
import android.app.Dialog
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import com.example.data.local.ProviderEntity
import com.example.data.local.ProviderType
import com.example.ui.AppDestination
import com.example.ui.IceController
import com.example.ui.components.IceUiKit
import com.example.ui.theme.IcePalette

object ProvidersAndDiscoveryViews {

    private var manualModelDraft = ""

    fun buildProviders(
        activity: Activity,
        palette: IcePalette,
        ice: IceController
    ): View {
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val p = IceUiKit.dp(activity, 14)
            setPadding(p, p, p, p)
        }

        val providers = ice.providers.value.sortedBy { it.priority }

        val topCard = IceUiKit.card(activity, palette).apply {
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                val col = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    addView(IceUiKit.titleText(activity, "Fournisseurs Cloud (${providers.size}/3)", palette, 16.5f))
                    addView(IceUiKit.bodyText(activity, "OpenAI-Compatible, Gemini REST ou Passerelle HTTPS", palette, muted = true, sp = 12f))
                }
                addView(col)
                if (providers.size < 3) {
                    addView(IceUiKit.primaryButton(activity, "+ Ajouter", palette, testTag = "add_provider_btn") {
                        showProviderEditor(activity, palette, ice, null)
                    })
                }
            }
            addView(row)
        }
        root.addView(topCard)
        root.addView(IceUiKit.space(activity, 8))

        // Android 4.0.x TLS 1.0 proxy tip
        root.addView(IceUiKit.card(activity, palette, elevated = true).apply {
            addView(IceUiKit.titleText(activity, "Conseil GT-P7500 (Android 4.0.1–4.0.4)", palette, 14f))
            addView(
                IceUiKit.bodyText(
                    activity,
                    "Stock Android 4.0.x ne gère pas TLS 1.2/1.3. Pour OpenAI ou Gemini sur tablette d'époque, configurez une Passerelle HTTPS locale/personnelle qui garde vos clés API sur serveur.",
                    palette,
                    muted = true,
                    sp = 12.5f
                )
            )
        })
        root.addView(IceUiKit.space(activity, 8))

        providers.forEach { p ->
            val pType = runCatching { ProviderType.valueOf(p.type) }.getOrDefault(ProviderType.OPENAI_COMPATIBLE)
            val card = IceUiKit.card(activity, palette).apply {
                val hdr = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    val col = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        addView(IceUiKit.titleText(activity, "P${p.priority} · ${p.name}", palette, 15f))
                        addView(IceUiKit.bodyText(activity, "${pType.label} · ${p.baseUrl}", palette, muted = true, sp = 12f))
                        addView(
                            IceUiKit.bodyText(
                                activity,
                                "Modèle : ${p.modelId.ifBlank { "non défini" }} · Clé : ${if (p.apiKey.isBlank()) "vide" else "••••"} · ${p.lastStatus}",
                                palette,
                                muted = true,
                                sp = 12f
                            )
                        )
                    }
                    addView(col)
                }
                addView(hdr)
                addView(IceUiKit.switchRow(activity, "Activer ce profil", "", p.enabled, palette) { checked ->
                    ice.toggleProviderEnabled(p, checked)
                })
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    addView(IceUiKit.outlinedButton(activity, "Modifier", palette) {
                        showProviderEditor(activity, palette, ice, p)
                    }.apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
                    addView(IceUiKit.hSpace(activity, 6))
                    addView(IceUiKit.outlinedButton(activity, "Modèles", palette) {
                        ice.selectDiscoveryProvider(p.id)
                        ice.navigate(AppDestination.DISCOVERY)
                    })
                    addView(IceUiKit.hSpace(activity, 6))
                    addView(IceUiKit.outlinedButton(activity, "Suppr.", palette, accentColor = palette.error) {
                        ice.deleteProvider(p)
                    })
                }
                addView(row)
            }
            root.addView(card)
            root.addView(IceUiKit.space(activity, 8))
        }

        return root
    }

    fun buildDiscovery(
        activity: Activity,
        palette: IcePalette,
        ice: IceController
    ): View {
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val p = IceUiKit.dp(activity, 14)
            setPadding(p, p, p, p)
        }

        val providers = ice.providers.value.sortedBy { it.priority }
        val state = ice.discoveryState.value
        val selectedId = state.selectedProviderId ?: providers.firstOrNull()?.id
        val models = ice.allModels.value.filter { it.providerId == selectedId }

        val pScroll = HorizontalScrollView(activity).apply { isHorizontalScrollBarEnabled = false }
        val pRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        providers.forEach { p ->
            pRow.addView(IceUiKit.chipButton(activity, p.name, p.id == selectedId, palette) {
                ice.selectDiscoveryProvider(p.id)
            })
            pRow.addView(IceUiKit.hSpace(activity, 6))
        }
        pScroll.addView(pRow)
        root.addView(pScroll)
        root.addView(IceUiKit.space(activity, 8))

        val controlCard = IceUiKit.card(activity, palette).apply {
            addView(IceUiKit.titleText(activity, "Découverte & Test de modèles", palette, 16f))
            addView(IceUiKit.space(activity, 6))
            addView(IceUiKit.primaryButton(activity, if (state.isDiscovering) "Interrogation…" else "Découvrir les modèles via API", palette) {
                ice.refreshModelsForSelectedProvider()
            })
            addView(IceUiKit.space(activity, 8))
            val manualEdit = IceUiKit.editText(activity, manualModelDraft, "Ajouter un ID modèle manuel (ex: gpt-4o-mini)", palette)
            addView(manualEdit)
            addView(IceUiKit.space(activity, 6))
            addView(IceUiKit.outlinedButton(activity, "Ajouter manuellement", palette) {
                manualModelDraft = manualEdit.text.toString()
                if (selectedId != null && manualModelDraft.isNotBlank()) {
                    ice.addManualModel(selectedId, manualModelDraft)
                    manualModelDraft = ""
                }
            })
            if (state.statusMessage.isNotBlank()) {
                addView(IceUiKit.space(activity, 8))
                addView(
                    IceUiKit.bodyText(
                        activity,
                        state.statusMessage,
                        palette.copy(onBackground = if (state.isError) palette.error else palette.localAccent),
                        sp = 13f
                    )
                )
            }
        }
        root.addView(controlCard)
        root.addView(IceUiKit.space(activity, 8))

        if (models.isEmpty()) {
            root.addView(IceUiKit.card(activity, palette).apply {
                addView(IceUiKit.bodyText(activity, "Aucun modèle enregistré pour ce profil.", palette, muted = true))
            })
        } else {
            models.forEach { m ->
                val card = IceUiKit.card(activity, palette).apply {
                    val top = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        val col = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                            addView(IceUiKit.titleText(activity, m.displayName, palette, 14.5f))
                            val sub = buildString {
                                append("Source : ${m.source}")
                                if (m.isVerified) append(" · Validé (${m.lastLatencyMs} ms)")
                                if (m.lastError.isNotBlank()) append(" · ${m.lastError}")
                            }
                            addView(IceUiKit.bodyText(activity, sub, palette, muted = true, sp = 12f))
                        }
                        addView(col)
                    }
                    addView(top)
                    addView(IceUiKit.space(activity, 6))
                    val testing = state.isTestingModel == m.modelId
                    addView(IceUiKit.primaryButton(activity, if (testing) "Test en cours…" else "Tester & Sélectionner", palette) {
                        if (selectedId != null) ice.testAndSelectModel(selectedId, m.modelId, true)
                    })
                }
                root.addView(card)
                root.addView(IceUiKit.space(activity, 6))
            }
        }

        return root
    }

    private fun showProviderEditor(
        activity: Activity,
        palette: IcePalette,
        ice: IceController,
        existing: ProviderEntity?
    ) {
        val dialog = Dialog(activity).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            window?.setBackgroundDrawable(ColorDrawable(0))
        }
        var selectedType = runCatching { ProviderType.valueOf(existing?.type ?: ProviderType.OPENAI_COMPATIBLE.name) }
            .getOrDefault(ProviderType.OPENAI_COMPATIBLE)

        val scroll = ScrollView(activity)
        val card = IceUiKit.card(activity, palette)

        card.addView(IceUiKit.titleText(activity, if (existing == null) "Nouveau fournisseur Cloud" else "Modifier « ${existing.name} »", palette, 16f))
        card.addView(IceUiKit.space(activity, 8))

        val typeButtons = mutableListOf<Pair<ProviderType, android.widget.TextView>>()
        val typeRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        fun refreshTypeChips() {
            typeRow.removeAllViews()
            typeButtons.clear()
            ProviderType.entries.forEach { t ->
                val chip = IceUiKit.chipButton(activity, t.label, t == selectedType, palette) {
                    selectedType = t
                    refreshTypeChips()
                }
                typeRow.addView(chip)
                typeRow.addView(IceUiKit.hSpace(activity, 4))
            }
        }
        refreshTypeChips()
        val typeScroll = HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            addView(typeRow)
        }
        card.addView(typeScroll)
        card.addView(IceUiKit.space(activity, 8))

        val nameEdit = IceUiKit.editText(activity, existing?.name ?: "", "Nom du profil", palette)
        val urlEdit = IceUiKit.editText(activity, existing?.baseUrl ?: "https://", "URL de base HTTPS", palette)
        val keyEdit = IceUiKit.editText(activity, existing?.apiKey ?: "", "Clé API (optionnelle sur passerelle)", palette, isPassword = true)
        val modelEdit = IceUiKit.editText(activity, existing?.modelId ?: "", "ID modèle (ex: gpt-4o-mini)", palette)
        val priorityEdit = IceUiKit.editText(activity, (existing?.priority ?: 1).toString(), "Priorité (1..3)", palette)
        val timeoutEdit = IceUiKit.editText(activity, (existing?.timeoutSeconds ?: 25).toString(), "Timeout secondes", palette)
        val headersEdit = IceUiKit.editText(activity, existing?.customHeadersJson ?: "{}", "En-têtes JSON ({})", palette)

        listOf(nameEdit, urlEdit, keyEdit, modelEdit, priorityEdit, timeoutEdit, headersEdit).forEach { e ->
            card.addView(e)
            card.addView(IceUiKit.space(activity, 6))
        }

        val btnRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(IceUiKit.outlinedButton(activity, "Annuler", palette) { dialog.dismiss() })
            addView(IceUiKit.hSpace(activity, 8))
            addView(IceUiKit.primaryButton(activity, "Enregistrer", palette) {
                val base = existing ?: ProviderEntity(
                    name = "",
                    baseUrl = "https://",
                    enabled = true
                )
                val updated = base.copy(
                    name = nameEdit.text.toString().trim().ifBlank { selectedType.label },
                    type = selectedType.name,
                    baseUrl = urlEdit.text.toString().trim(),
                    apiKey = keyEdit.text.toString().trim(),
                    modelId = modelEdit.text.toString().trim(),
                    priority = (priorityEdit.text.toString().toIntOrNull() ?: 1).coerceIn(1, 3),
                    timeoutSeconds = (timeoutEdit.text.toString().toIntOrNull() ?: 25).coerceIn(5, 120),
                    customHeadersJson = headersEdit.text.toString().trim().ifBlank { "{}" },
                    enabled = true
                )
                ice.saveProvider(updated)
                dialog.dismiss()
            }.apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
        }
        card.addView(btnRow)
        scroll.addView(card)

        dialog.setContentView(scroll)
        val w = (activity.resources.displayMetrics.widthPixels * 0.92f).toInt().coerceAtMost(IceUiKit.dp(activity, 540))
        dialog.window?.setLayout(w, ViewGroup.LayoutParams.WRAP_CONTENT)
        dialog.show()
    }
}
