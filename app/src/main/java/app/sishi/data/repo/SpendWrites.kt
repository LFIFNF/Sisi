package app.sishi.data.repo

import app.sishi.data.db.*
import app.sishi.domain.*

/** Business writes run inside the repository's session transaction. */
internal class SpendWrites(private val dao: SishiDao) {
    suspend fun addSpend(s: SpendEntity): SpendError? {
        val available = balance(dao.allArrangements(), dao.allSpends(), dao.policies())
        validateSpend(s.amount, s.note, available)?.let { return it }
        dao.insertSpend(s)
        return null
    }

    suspend fun updateSpend(s: SpendEntity): SpendError? {
        val available = balance(
            dao.allArrangements(),
            dao.allSpends().filterNot { it.id == s.id }, dao.policies()
        )
        validateSpend(s.amount, s.note, available)?.let { return it }
        dao.updateSpend(s)
        return null
    }

    suspend fun deleteSpend(id: String): Unit {
        dao.deleteSpend(id)
    }
}
