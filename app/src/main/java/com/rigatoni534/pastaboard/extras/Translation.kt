package com.rigatoni534.pastaboard.extras

import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation as MlTranslation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * On-device translation (Google ML Kit). Models are downloaded once, only if the user opts in;
 * after that, translating happens entirely on the phone.
 */
object Translation {
    /** English is the "home" language: you type in it and translate to/from the chosen one. */
    const val Home = TranslateLanguage.ENGLISH

    /** Every language ML Kit supports (except English), sorted by display name. */
    val languages: List<Pair<String, String>> by lazy {
        TranslateLanguage.getAllLanguages()
            .filter { it != Home }
            .map { it to displayName(it) }
            .sortedBy { it.second }
    }

    fun displayName(code: String): String =
        Locale.forLanguageTag(code).getDisplayLanguage(Locale.getDefault()).replaceFirstChar { it.titlecase() }

    /** Two-letter tag for tight spots, like "EN". */
    fun shortName(code: String): String = code.substringBefore('-').uppercase()

    suspend fun isDownloaded(code: String): Boolean {
        val models = RemoteModelManager.getInstance().getDownloadedModels(TranslateRemoteModel::class.java).await()
        return models.any { it.language == code }
    }

    /** Downloads the models for English <-> [code] (about 30 MB per language). */
    suspend fun download(code: String) {
        val translator = MlTranslation.getClient(
            TranslatorOptions.Builder().setSourceLanguage(Home).setTargetLanguage(code).build(),
        )
        try {
            translator.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
        } finally {
            translator.close()
        }
    }

    suspend fun delete(code: String) {
        RemoteModelManager.getInstance().deleteDownloadedModel(TranslateRemoteModel.Builder(code).build()).await()
    }

    suspend fun translate(text: String, from: String, to: String): String {
        val translator = MlTranslation.getClient(
            TranslatorOptions.Builder().setSourceLanguage(from).setTargetLanguage(to).build(),
        )
        return try {
            translator.translate(text).await()
        } finally {
            translator.close()
        }
    }
}

/** Waits for a Play services Task without pulling in another library. */
private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
    addOnCanceledListener { cont.cancel() }
}
