package com.vm.dialer.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "speed_dial")
data class SpeedDialEntity(
    @PrimaryKey
    @ColumnInfo(name = "key")
    val key: Int,
    @ColumnInfo(name = "contact_lookup_key")
    val contactLookupKey: String?,
    @ColumnInfo(name = "number")
    val number: String
)

@Entity(tableName = "contact_sim_preference")
data class ContactSimPreferenceEntity(
    @PrimaryKey
    @ColumnInfo(name = "contact_lookup_key")
    val contactLookupKey: String,
    @ColumnInfo(name = "sim_id")
    val simId: String
)
