from pathlib import Path
repo_p = Path(r"E:\sisi\app\src\main\java\app\sishi\data\repo\SishiRepository.kt")
repo = repo_p.read_text(encoding="utf-8")
repo = repo.replace(
    """    suspend fun saveRecurrence(entity: app.sishi.data.db.RecurrenceEntity): Unit = write {
        dao.upsertRecurrence(entity)
    }

    suspend fun deleteRecurrence(id: String): Unit = write {
        dao.deleteRecurrence(id)
    }

    suspend fun deleteRecurrenceForNode(nodeId: String): Unit = write {
        dao.deleteRecurrenceForNode(nodeId)
    }
}""",
    """    suspend fun saveRecurrence(entity: app.sishi.data.db.RecurrenceEntity): Unit = guard {
        dao.upsertRecurrence(entity)
    }

    suspend fun deleteRecurrence(id: String): Unit = guard {
        dao.deleteRecurrence(id)
    }

    suspend fun deleteRecurrenceForNode(nodeId: String): Unit = guard {
        dao.deleteRecurrenceForNode(nodeId)
    }
}
""",
)
repo_p.write_text(repo, encoding="utf-8")
print("repo guard ok")

# NodeEditSheet OptIn on StandaloneRecurrenceSheet
ne = Path(r"E:\sisi\app\src\main\java\app\sishi\ui\sheet\NodeEditSheet.kt")
t = ne.read_text(encoding="utf-8")
if "@OptIn(ExperimentalMaterial3Api::class)\n@Composable\nfun StandaloneRecurrenceSheet" not in t:
    t = t.replace(
        "@Composable\nfun StandaloneRecurrenceSheet(",
        "@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)\n@Composable\nfun StandaloneRecurrenceSheet(",
    )
    ne.write_text(t, encoding="utf-8")
    print("optin standalone")
