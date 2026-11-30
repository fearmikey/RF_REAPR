package com.fearmikey.rf_reapr.data.telephony

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.CellIdentityNr
import android.telephony.CellInfo
import android.telephony.CellInfoCdma
import android.telephony.CellInfoGsm
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.CellInfoTdscdma
import android.telephony.CellInfoWcdma
import android.telephony.CellSignalStrengthNr
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.fearmikey.rf_reapr.domain.service.CellAnalyzer
import com.fearmikey.rf_reapr.domain.service.CellSummary
import com.fearmikey.rf_reapr.domain.service.CellTech
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Reads the serving and neighbouring cells from the modem and maps them to the pure
 * [CellSummary] model. Shared by the Cellular Tower Recon screen and Audit Mode.
 */
class CellInfoReader(context: Context) {
    private val appContext = context.applicationContext
    private val telephony = appContext.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager

    /** Cell identities are location data: Android requires fine location plus phone state. */
    fun hasPermission(): Boolean = REQUIRED_PERMISSIONS.all {
        ContextCompat.checkSelfPermission(appContext, it) == PackageManager.PERMISSION_GRANTED
    }

    /** Registered cells first, then strongest first. Empty without permission, SIM or modem. */
    suspend fun read(): List<CellSummary> {
        val manager = telephony ?: return emptyList()
        if (!hasPermission()) return emptyList()
        return manager.freshCellInfo(appContext).mapNotNull { it.toSummary() }
            .sortedWith(compareByDescending<CellSummary> { it.registered }.thenByDescending { it.dbm ?: -200 })
    }

    companion object {
        val REQUIRED_PERMISSIONS = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.READ_PHONE_STATE)
    }
}

@Suppress("DEPRECATION")
private fun CellInfo.toSummary(): CellSummary? {
    val v = CellAnalyzer
    val level = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) cellSignalStrength.level else 0
    return when {
        this is CellInfoLte -> {
            val id = cellIdentity
            val s = cellSignalStrength
            CellSummary(
                CellTech.LTE, isRegistered,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) id.mccString else v.valid(id.mcc)?.toString(),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) id.mncString else v.valid(id.mnc)?.toString(),
                v.valid(id.ci)?.toLong(), v.valid(id.tac), v.valid(id.pci),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) v.valid(id.earfcn) else null,
                v.valid(s.dbm), s.level,
                rsrq = v.valid(s.rsrq),
                sinr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) v.valid(s.rssnr) else null,
                timingAdvance = v.valid(s.timingAdvance),
                bandwidthKhz = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) v.valid(id.bandwidth) else null,
                operator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) id.operatorAlphaShort?.toString() else null
            )
        }
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && this is CellInfoNr -> {
            val id = cellIdentity as CellIdentityNr
            val s = cellSignalStrength as CellSignalStrengthNr
            CellSummary(
                CellTech.NR, isRegistered, id.mccString, id.mncString,
                v.valid(id.nci), v.valid(id.tac), v.valid(id.pci), v.valid(id.nrarfcn),
                v.valid(s.ssRsrp) ?: v.valid(s.dbm), s.level,
                rsrq = v.valid(s.ssRsrq), sinr = v.valid(s.ssSinr),
                operator = id.operatorAlphaShort?.toString()
            )
        }
        this is CellInfoWcdma -> {
            val id = cellIdentity
            CellSummary(
                CellTech.WCDMA, isRegistered,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) id.mccString else v.valid(id.mcc)?.toString(),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) id.mncString else v.valid(id.mnc)?.toString(),
                v.valid(id.cid)?.toLong(), v.valid(id.lac), v.valid(id.psc),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) v.valid(id.uarfcn) else null,
                v.valid(cellSignalStrength.dbm), cellSignalStrength.level
            )
        }
        this is CellInfoGsm -> {
            val id = cellIdentity
            CellSummary(
                CellTech.GSM, isRegistered,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) id.mccString else v.valid(id.mcc)?.toString(),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) id.mncString else v.valid(id.mnc)?.toString(),
                v.valid(id.cid)?.toLong(), v.valid(id.lac),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) v.valid(id.bsic) else null,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) v.valid(id.arfcn) else null,
                v.valid(cellSignalStrength.dbm), cellSignalStrength.level,
                timingAdvance = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) v.valid(cellSignalStrength.timingAdvance) else null
            )
        }
        this is CellInfoCdma -> CellSummary(
            CellTech.CDMA, isRegistered, null, null,
            v.valid(cellIdentity.basestationId)?.toLong(), v.valid(cellIdentity.networkId), null, null,
            v.valid(cellSignalStrength.dbm), cellSignalStrength.level
        )
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && this is CellInfoTdscdma -> CellSummary(
            CellTech.TDSCDMA, isRegistered, cellIdentity.mccString, cellIdentity.mncString,
            v.valid(cellIdentity.cid)?.toLong(), v.valid(cellIdentity.lac), v.valid(cellIdentity.cpid), v.valid(cellIdentity.uarfcn),
            v.valid(cellSignalStrength.dbm), cellSignalStrength.level
        )
        else -> null
    }.let { it?.copy(level = if (it.level == 0) level else it.level) }
}

@SuppressLint("MissingPermission")
private suspend fun TelephonyManager.freshCellInfo(context: Context): List<CellInfo> {
    // requestCellInfoUpdate (API 29+) asks the modem for new data; allCellInfo may be minutes old.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val fresh = runCatching {
            withTimeoutOrNull(4000) {
                suspendCancellableCoroutine<List<CellInfo>> { cont ->
                    requestCellInfoUpdate(ContextCompat.getMainExecutor(context), object : TelephonyManager.CellInfoCallback() {
                        override fun onCellInfo(cellInfo: MutableList<CellInfo>) {
                            if (cont.isActive) cont.resume(cellInfo)
                        }
                        override fun onError(errorCode: Int, detail: Throwable?) {
                            if (cont.isActive) cont.resume(emptyList())
                        }
                    })
                }
            }
        }.getOrNull()
        if (!fresh.isNullOrEmpty()) return fresh
    }
    return runCatching { allCellInfo }.getOrNull().orEmpty()
}
