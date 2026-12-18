package com.tuapp.registroescolar.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface SchoolDao {
    @Transaction
    @Query("SELECT * FROM groups ORDER BY name ASC")
    fun getAllGroupsWithStudents(): Flow<List<GroupWithStudents>>

    @Transaction
    @Query("SELECT * FROM groups WHERE id = :groupId")
    fun getGroupWithStudents(groupId: Long): Flow<GroupWithStudents?>

    @Query("SELECT * FROM groups WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun findGroupByName(name: String): GroupEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroup(group: GroupEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroups(groups: List<GroupEntity>): List<Long>

    @Delete
    suspend fun deleteGroup(group: GroupEntity)

    @Transaction
    @Query("SELECT * FROM students WHERE id = :studentId")
    fun getStudentWithRecords(studentId: Long): Flow<StudentWithRecords?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudent(student: StudentEntity): Long

    @Delete
    suspend fun deleteStudent(student: StudentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAssignment(assignment: AssignmentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAssignments(assignments: List<AssignmentEntity>)

    @Delete
    suspend fun deleteAssignment(assignment: AssignmentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttendance(attendance: AttendanceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttendances(attendances: List<AttendanceEntity>)

    @Query("DELETE FROM attendance WHERE studentId = :studentId AND date = :date")
    suspend fun deleteAttendanceByStudentAndDate(studentId: Long, date: String)

    @Delete
    suspend fun deleteAttendance(attendance: AttendanceEntity)

    @Query("DELETE FROM groups")
    suspend fun clearAllGroups()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudents(students: List<StudentEntity>): List<Long>

    @Transaction
    suspend fun saveGroupAttendance(date: String, entries: List<Pair<Long, AttendanceStatus>>) {
        entries.forEach { (studentId, status) ->
            deleteAttendanceByStudentAndDate(studentId, date)
            insertAttendance(AttendanceEntity(studentId = studentId, date = date, status = status))
        }
    }

    @Transaction
    suspend fun restoreFullBackup(
        groups: List<GroupEntity>,
        students: List<StudentEntity>,
        assignments: List<AssignmentEntity>,
        attendances: List<AttendanceEntity>
    ) {
        clearAllGroups()
        insertGroups(groups)
        insertStudents(students)
        insertAssignments(assignments)
        insertAttendances(attendances)
    }
}