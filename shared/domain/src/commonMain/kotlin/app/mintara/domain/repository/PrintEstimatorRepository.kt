package app.mintara.domain.repository

import app.mintara.domain.printestimator.FilamentRecord
import app.mintara.domain.printestimator.PrinterProfile
import app.mintara.domain.printestimator.SavedPrintEstimate
import kotlinx.coroutines.flow.Flow

interface PrintEstimatorRepository {
    fun observeFilaments(workspaceId: String): Flow<List<FilamentRecord>>
    fun observePrinterProfiles(workspaceId: String): Flow<List<PrinterProfile>>
    fun observeEstimates(workspaceId: String): Flow<List<SavedPrintEstimate>>

    suspend fun saveFilament(filament: FilamentRecord, nowUtc: Long): FilamentRecord
    suspend fun savePrinterProfile(profile: PrinterProfile, nowUtc: Long): PrinterProfile
    suspend fun saveEstimate(estimate: SavedPrintEstimate, nowUtc: Long): SavedPrintEstimate
    suspend fun updateEstimate(estimate: SavedPrintEstimate, nowUtc: Long): SavedPrintEstimate
    suspend fun deleteEstimate(workspaceId: String, estimateId: String, nowUtc: Long)
}
