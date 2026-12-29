package com.devesh.vedahostelwarden.data.local.dao

import androidx.room.*
import com.devesh.vedahostelwarden.data.local.entity.HostelContactEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HostelContactDao {

    @Query("SELECT * FROM contacts WHERE hostelId = :hostelId ORDER BY priority ASC, name ASC")
    fun getContactsFlow(hostelId: String): Flow<List<HostelContactEntity>>

    @Query("SELECT * FROM contacts WHERE contactId = :contactId")
    suspend fun getContactById(contactId: String): HostelContactEntity?

    @Query("SELECT * FROM contacts WHERE hostelId = :hostelId")
    suspend fun getContactsForHostel(hostelId: String): List<HostelContactEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContact(contact: HostelContactEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContacts(contacts: List<HostelContactEntity>)

    @Update
    suspend fun updateContact(contact: HostelContactEntity)

    @Query("DELETE FROM contacts WHERE contactId = :contactId")
    suspend fun deleteContact(contactId: String)
}
