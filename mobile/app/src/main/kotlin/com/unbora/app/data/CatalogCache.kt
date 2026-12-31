package com.unbora.app.data

import com.unbora.core.City
import com.unbora.core.CityPhoto
import com.unbora.core.Place
import com.unbora.core.Sight
import com.unbora.core.UnboraApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.io.File
import java.io.IOException

@Serializable
data class Catalog(
    val places: List<Place> = emptyList(),
    val photo: CityPhoto? = null,
    val sights: List<Sight> = emptyList(),
    val updatedAt: Long = 0,
)

/** Um arquivo por cidade. Com ele o app abre sem rede. */
class CatalogCache(private val folder: File) {
    suspend fun read(city: City): Catalog? = withContext(Dispatchers.IO) {
        val file = file(city)
        if (!file.exists()) null
        else runCatching { UnboraApi.json.decodeFromString<Catalog>(file.readText()) }.getOrNull()
    }

    /** O cache é conveniência: se o disco falhar, o app segue com o que está na memória. */
    suspend fun write(city: City, catalog: Catalog) {
        withContext(Dispatchers.IO) {
            try {
                folder.mkdirs()
                val draft = File.createTempFile("catalogo", null, folder)
                draft.writeText(UnboraApi.json.encodeToString(catalog))
                if (!draft.renameTo(file(city))) draft.delete()
                folder.listFiles().orEmpty().sortedByDescending { it.lastModified() }.drop(MAX_CITIES).forEach { it.delete() }
            } catch (_: IOException) {
            }
        }
    }

    private fun file(city: City) = File(folder, "${city.key}.json")

    private companion object {
        const val MAX_CITIES = 6
    }
}
