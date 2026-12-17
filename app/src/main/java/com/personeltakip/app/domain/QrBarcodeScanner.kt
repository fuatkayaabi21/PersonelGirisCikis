package com.personeltakip.app.domain

import com.personeltakip.app.data.local.EmployeeDao
import com.personeltakip.app.data.local.EmployeeEntity

object QrBarcodeLookup {

    fun normalize(rawCode: String): String = rawCode.trim()

    suspend fun resolveEmployee(
        employeeDao: EmployeeDao,
        rawCode: String
    ): EmployeeEntity? {
        val clean = normalize(rawCode)
        if (clean.isEmpty()) return null
        return employeeDao.findActiveByQrCode(clean)
    }

    suspend fun resolveAnyEmployee(
        employeeDao: EmployeeDao,
        rawCode: String
    ): EmployeeEntity? {
        val clean = normalize(rawCode)
        if (clean.isEmpty()) return null
        return employeeDao.findAnyByQrCode(clean)
    }
}
