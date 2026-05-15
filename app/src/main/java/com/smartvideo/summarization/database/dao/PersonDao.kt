package com.smartvideo.summarization.database.dao

import com.smartvideo.summarization.database.entity.PersonEntity
import io.objectbox.Box
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Data-access for [PersonEntity].
 * All calls are synchronous against ObjectBox; callers should run them
 * on a background dispatcher.
 */
@Singleton
class PersonDao @Inject constructor(
    private val box: Box<PersonEntity>
) {
    fun getAll(): List<PersonEntity> = box.all
    fun insert(person: PersonEntity): Long = box.put(person)
    fun deleteById(id: Long): Boolean = box.remove(id)
    fun deleteAll() = box.removeAll()
    fun count(): Long = box.count()
    fun getById(id: Long): PersonEntity? = box.get(id)
}
