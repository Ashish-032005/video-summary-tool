package com.smartvideo.summarization.domain.usecase

import com.smartvideo.summarization.data.repository.PersonRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RegisterPersonUseCase @Inject constructor(
    private val personRepository: PersonRepository
) {
    suspend operator fun invoke(name: String, embedding: FloatArray): Result<Long> = runCatching {
        require(name.isNotBlank()) { "Name cannot be blank" }
        require(embedding.isNotEmpty()) { "Embedding cannot be empty" }
        personRepository.register(name, embedding)
    }
}
