package com.example.ilmihal

import com.example.data.local.dao.IlmihalDao
import com.example.data.local.entity.IlmihalEntryEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class IlmihalRepository(private val ilmihalDao: IlmihalDao) {
    val allEntriesFlow: Flow<List<IlmihalEntryEntity>> = ilmihalDao.observeAll()

    suspend fun ensureStarterCatalogSeeded() = withContext(Dispatchers.IO) {
        val existing = ilmihalDao.observeAll().first()
        if (existing.isEmpty()) {
            ilmihalDao.upsertAll(IlmihalCatalog.starterEntries())
        }
    }

    suspend fun setBookmarked(id: String, bookmarked: Boolean) = withContext(Dispatchers.IO) {
        ilmihalDao.setBookmarked(id, bookmarked)
    }

    suspend fun importLicensedJsonPack(rawJson: String): IlmihalPackParseResult = withContext(Dispatchers.IO) {
        val parsed = IlmihalPackParser.parseAndValidate(rawJson)
        if (parsed is IlmihalPackParseResult.Valid) {
            val bookmarkedIds = ilmihalDao.observeBookmarked().first().map { it.id }.toSet()
            val merged = parsed.entries.map { entry ->
                entry.copy(isBookmarked = entry.id in bookmarkedIds)
            }
            ilmihalDao.upsertAll(merged)
        }
        parsed
    }
}
