package com.tungstenopower.app

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import java.util.UUID

// --- Entidades Jarvis ---

@Entity(tableName = "clientes")
data class ClienteEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val nombre: String,
    val telefono: String = "",
    val direccion: String = "",
    val notas: String = "",
    val empresa: String = "",
    val cuitDni: String = "",
    val condicionFiscal: String = ""
)

@Entity(tableName = "equipos")
data class EquipoEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val nombre: String,
    val cliente: String = "",
    val marcaModelo: String = "",
    val serie: String = "",
    val estado: String = "En servicio",
    val refrigerante: String = "",
    val ubicacion: String = "",
    val fechaInstalacion: String = ""
)

@Entity(tableName = "facturas")
data class FacturaEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val cliente: String,
    val concepto: String,
    val importe: Double,
    val vencimiento: String = "",
    val cobrada: Boolean = false,
    val entregado: Double = 0.0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "movimientos")
data class MovimientoEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val tipo: String, // "INGRESO" o "SALIDA"
    val concepto: String,
    val importe: Double,
    val fecha: String,
    val pagoProgramadoId: String = "",
    val facturaId: String = "",
    val periodo: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "pagos_programados")
data class PagoProgramadoEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val nombre: String,
    val importe: Double = 0.0,
    val diaVencimiento: Int = 10,
    val periodoPagado: String = ""
)

// --- Entidades Spark (Unificadas) ---

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val amount: Double = 0.0,
    val concept: String = "",
    val category: String = "Varios",
    val rawVoiceText: String = "",
    val isIncome: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val herramientas: String = "", // JSON list
    val herramientasMarcadas: String = "" // JSON list
)

// --- DAOs ---

@Dao
interface JarvisDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCliente(cliente: ClienteEntity)
    @Query("SELECT * FROM clientes ORDER BY nombre ASC")
    fun getAllClientes(): Flow<List<ClienteEntity>>
    @Query("SELECT * FROM clientes WHERE nombre LIKE :nombre LIMIT 1")
    suspend fun findClienteByNombre(nombre: String): ClienteEntity?
    @Query("DELETE FROM clientes WHERE id = :id")
    suspend fun deleteCliente(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEquipo(equipo: EquipoEntity)
    @Query("SELECT * FROM equipos")
    fun getAllEquipos(): Flow<List<EquipoEntity>>
    @Query("DELETE FROM equipos WHERE id = :id")
    suspend fun deleteEquipo(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFactura(factura: FacturaEntity)
    @Query("SELECT * FROM facturas ORDER BY createdAt DESC")
    fun getAllFacturas(): Flow<List<FacturaEntity>>
    @Query("DELETE FROM facturas WHERE id = :id")
    suspend fun deleteFactura(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMovimiento(movimiento: MovimientoEntity)
    @Query("SELECT * FROM movimientos ORDER BY createdAt DESC")
    fun getAllMovimientos(): Flow<List<MovimientoEntity>>
    @Query("DELETE FROM movimientos WHERE id = :id")
    suspend fun deleteMovimiento(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPago(pago: PagoProgramadoEntity)
    @Query("SELECT * FROM pagos_programados")
    fun getAllPagos(): Flow<List<PagoProgramadoEntity>>
    @Query("DELETE FROM pagos_programados WHERE id = :id")
    suspend fun deletePago(id: String)
}

@Dao
interface ExpenseDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: ExpenseEntity)
    @Query("SELECT SUM(amount) FROM expenses WHERE isIncome = 0 AND createdAt >= :startOfDayTimestamp")
    fun getTodayTotalExpensesFlow(startOfDayTimestamp: Long): Flow<Double?>
    @Query("SELECT SUM(amount) FROM expenses WHERE isIncome = 1 AND createdAt >= :startOfDayTimestamp")
    fun getTodayTotalIncomeFlow(startOfDayTimestamp: Long): Flow<Double?>
    @Query("SELECT * FROM expenses ORDER BY createdAt DESC")
    fun getAllExpensesFlow(): Flow<List<ExpenseEntity>>
    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteExpense(id: String)
    @Query("DELETE FROM expenses WHERE id IN (:ids)")
    suspend fun deleteMultipleExpenses(ids: List<String>)
    @Query("DELETE FROM expenses")
    suspend fun deleteAllExpenses()
}

@Dao
interface TaskDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity)
    @Query("SELECT COUNT(*) FROM tasks WHERE isCompleted = 0")
    fun getPendingTasksCountFlow(): Flow<Int>
    @Query("SELECT * FROM tasks ORDER BY isCompleted ASC, createdAt DESC")
    fun getAllTasksFlow(): Flow<List<TaskEntity>>
    @Query("UPDATE tasks SET isCompleted = :completed WHERE id = :taskId")
    suspend fun updateTaskStatus(taskId: String, completed: Boolean)
    @Query("DELETE FROM tasks WHERE id = :taskId")
    suspend fun deleteTask(taskId: String)
    @Query("DELETE FROM tasks WHERE id IN (:ids)")
    suspend fun deleteMultipleTasks(ids: List<String>)
    @Query("DELETE FROM tasks")
    suspend fun deleteAllTasks()
}

@Database(entities = [
    ClienteEntity::class, EquipoEntity::class, FacturaEntity::class, 
    MovimientoEntity::class, PagoProgramadoEntity::class,
    ExpenseEntity::class, TaskEntity::class
], version = 4, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun jarvisDao(): JarvisDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun taskDao(): TaskDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val passphrase = "TUNGSTENO_POWER_SECURE_2026".toByteArray()
                val factory = net.sqlcipher.database.SupportFactory(passphrase)
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "tungsteno_power_master.db"
                )
                    .openHelperFactory(factory)
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
