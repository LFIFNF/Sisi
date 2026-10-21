package app.sishi.domain

import app.sishi.data.db.ArrangementEntity
import app.sishi.data.db.ModeSettings
import app.sishi.data.db.NodeEntity
import app.sishi.data.session.DataSnapshot
import org.junit.Assert.assertEquals
import org.junit.Test

class V046SourceSnapshotsPerfTest {
    private fun fixture(size: Int): DataSnapshot {
        val stamp = "2026-10-01T00:00:00Z"
        val nodes = (0 until size).map { index ->
            NodeEntity("n$index", null, "项目$index", 0, null, stamp, index)
        }
        val arrangements = (0 until size).map { index ->
            ArrangementEntity("a$index", "2026-10-01", "morning", "任务$index",
                "n$index", null, null, stamp)
        }
        return DataSnapshot(nodes, arrangements, emptyList(), emptyList(), ModeSettings(), 0)
    }

    private fun samples(action: () -> Unit): List<Long> {
        action()
        return List(5) {
            val start = System.nanoTime()
            action()
            (System.nanoTime() - start) / 1_000_000
        }.sorted()
    }

    private fun summary(values: List<Long>) = "median=${values[values.size / 2]}ms p95=${values.last()}ms"

    @Test
    fun `source snapshot backfill preserves paths at one thousand and ten thousand rows`() {
        val small = fixture(1_000)
        var expected = emptyList<String>()
        val baseline = samples {
            expected = small.arrangements.map { arrangement ->
                encodeSource(sourceChain(small.nodes, arrangement.nodeId))
            }
        }
        val optimizedSmall = samples { withSourceSnapshots(small) }
        val smallResult = withSourceSnapshots(small)
        assertEquals(expected, smallResult.arrangements.map { it.sourcePath })

        val largeFixture = fixture(10_000)
        val optimizedLarge = samples { withSourceSnapshots(largeFixture) }
        val large = withSourceSnapshots(largeFixture)
        assertEquals(10_000, large.arrangements.size)
        assertEquals(10_000, large.arrangements.count { it.sourcePath.isNotEmpty() })
        println("source snapshots JVM benchmark (1k nodes/rows): naive ${summary(baseline)}, indexed ${summary(optimizedSmall)}")
        println("source snapshots JVM benchmark (10k nodes/rows): indexed ${summary(optimizedLarge)}")
    }
}
