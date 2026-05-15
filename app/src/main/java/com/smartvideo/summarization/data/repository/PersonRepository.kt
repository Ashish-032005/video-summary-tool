package com.smartvideo.summarization.data.repository

import com.smartvideo.summarization.database.dao.PersonDao
import com.smartvideo.summarization.database.entity.PersonEntity
import com.smartvideo.summarization.domain.model.Person
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repository for face-database persons.
 *
 * Exposes a [StateFlow] of the current people for reactive UI; mutations
 * write through to ObjectBox and refresh the flow.
 */
@Singleton
class PersonRepository @Inject constructor(
    private val dao: PersonDao
) {
    private val _people = MutableStateFlow<List<Person>>(emptyList())
    val people: StateFlow<List<Person>> = _people.asStateFlow()

    init { refresh() }

    fun refresh() {
        _people.value = dao.getAll().map { it.toDomain() }
    }

    suspend fun register(name: String, embedding: FloatArray): Long = withContext(Dispatchers.IO) {
        val id = dao.insert(PersonEntity(name = name.trim(), embedding = embedding))
        refresh()
        id
    }

    suspend fun delete(id: Long): Boolean = withContext(Dispatchers.IO) {
        val ok = dao.deleteById(id)
        refresh()
        ok
    }

    suspend fun all(): List<PersonEntity> = withContext(Dispatchers.IO) { dao.getAll() }

    private fun PersonEntity.toDomain() = Person(id = id, name = name, createdAt = createdAt)
}
