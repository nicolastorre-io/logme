package com.nicolastorreio.logme.data.db

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import com.nicolastorreio.logme.domain.model.VariableType

@Entity(tableName = "notebook", indices = [Index(value = ["name"], unique = true)])
data class NotebookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Minutes after midnight, null = no reminder. */
    @ColumnInfo(name = "reminder_minutes") val reminderMinutes: Int?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    /** Only listed once the user has asked for the hidden notebooks (see NotebookRepository). */
    @ColumnInfo(defaultValue = "0") val hidden: Boolean = false,
)

@Entity(tableName = "variable", indices = [Index(value = ["name"], unique = true)])
data class VariableEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: VariableType,
    val multiple: Boolean,
    val unit: String?,
    @ColumnInfo(name = "min_value") val minValue: Double?,
    @ColumnInfo(name = "max_value") val maxValue: Double?,
    val archived: Boolean,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

/** Options of a CHOICE variable. Archived, never deleted alone, so old notations keep their label. */
@Entity(
    tableName = "variable_option",
    foreignKeys = [
        ForeignKey(
            entity = VariableEntity::class,
            parentColumns = ["id"],
            childColumns = ["variable_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("variable_id")],
)
data class VariableOptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "variable_id") val variableId: Long,
    val label: String,
    val position: Int,
    val archived: Boolean = false,
)

/** Which variables a notebook follows, in display order. */
@Entity(
    tableName = "notebook_variable",
    primaryKeys = ["notebook_id", "variable_id"],
    foreignKeys = [
        ForeignKey(
            entity = NotebookEntity::class,
            parentColumns = ["id"],
            childColumns = ["notebook_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = VariableEntity::class,
            parentColumns = ["id"],
            childColumns = ["variable_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("variable_id")],
)
data class NotebookVariableEntity(
    @ColumnInfo(name = "notebook_id") val notebookId: Long,
    @ColumnInfo(name = "variable_id") val variableId: Long,
    val position: Int,
)

/** One value of one variable in one notebook. Columns explained in NotationValueCodec. */
@Entity(
    tableName = "notation",
    foreignKeys = [
        ForeignKey(
            entity = NotebookEntity::class,
            parentColumns = ["id"],
            childColumns = ["notebook_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = VariableEntity::class,
            parentColumns = ["id"],
            childColumns = ["variable_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index("notebook_id", "variable_id", "recorded_at"),
        Index("variable_id"),
    ],
)
data class NotationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "notebook_id") val notebookId: Long,
    @ColumnInfo(name = "variable_id") val variableId: Long,
    /** Epoch milliseconds, UTC. */
    @ColumnInfo(name = "recorded_at") val recordedAt: Long,
    @ColumnInfo(name = "value_num") val valueNum: Double?,
    @ColumnInfo(name = "value_text") val valueText: String?,
)
