package tw.crystalquarry.data

import tw.crystalquarry.core.*
import java.io.*
import java.util.zip.CRC32

/** V2 atomically stores both modes, progress and the complete active level snapshot. */
object SaveCodecV2 {
    fun encode(save: SaveData): ByteArray {
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).use { out ->
            out.writeInt(0x43515932)
            out.writeInt(2)
            val legacy = SaveCodec.encode(save)
            out.writeInt(legacy.size)
            out.write(legacy)
            out.writeInt(save.completed.size)
            save.completed.sorted().forEach(out::writeInt)
            out.writeBoolean(save.campaign != null)
            save.campaign?.let { run ->
                val l = run.level
                out.writeInt(l.id); out.writeInt(l.version)
                out.writeUTF(l.title); out.writeUTF(l.hint)
                out.writeUTF(l.goal.kind.name); out.writeLong(l.goal.target)
                out.writeInt(l.moveLimit ?: 0); out.writeInt(l.stoneEvery); out.writeInt(l.stoneHits)
                l.initialBoard.forEach(out::writeInt); out.writeLong(l.seed)
                val s = run.state
                s.board.forEach(out::writeInt)
                out.writeLong(s.score); out.writeInt(s.highest); out.writeInt(s.untilStone)
                out.writeInt(s.stonesBroken); out.writeInt(s.turns); out.writeBoolean(s.over); out.writeLong(s.rngState)
            }
        }
        val payload = buffer.toByteArray()
        return ByteArrayOutputStream().also {
            it.write(payload)
            DataOutputStream(it).writeLong(CRC32().apply { update(payload) }.value)
        }.toByteArray()
    }

    fun decode(bytes: ByteArray): SaveData {
        require(bytes.size in 59..16384)
        val payload = bytes.copyOf(bytes.size - 8)
        val crc = DataInputStream(ByteArrayInputStream(bytes, bytes.size - 8, 8)).readLong()
        require(CRC32().apply { update(payload) }.value == crc) { "Corrupted save" }
        return DataInputStream(ByteArrayInputStream(payload)).use { input ->
            require(input.readInt() == 0x43515932 && input.readInt() == 2) { "Unsupported save version" }
            val length = input.readInt().also { require(it in 43..1024) }
            val legacy = SaveCodec.decode(ByteArray(length).also(input::readFully))
            val count = input.readInt().also { require(it in 0..10) }
            val completed = List(count) { input.readInt().also { require(it in 1..10) } }.toSet()
            require(completed.size == count && completed.sorted() == (1..count).toList())
            val campaign = if (!input.readBoolean()) null else {
                val id = input.readInt().also { require(it in 1..10) }
                val version = input.readInt().also { require(it > 0) }
                val title = input.readUTF().also { require(it.length in 1..100) }
                val hint = input.readUTF().also { require(it.length <= 500) }
                val kind = GoalKind.valueOf(input.readUTF())
                val target = input.readLong().also { require(it in 1..1_000_000_000) }
                val limit = input.readInt().also { require(it in 0..10000) }.takeIf { it > 0 }
                val every = input.readInt().also { require(it in 1..100) }
                val hits = input.readInt().also { require(it in 1..2) }
                fun board() = List(25) { input.readInt().also { require(it in -2..1_000_000) } }
                val initial = board()
                val seed = input.readLong().also { require(it in 0..0xffffffffL) }
                val level = LevelSpec(id, version, title, hint, LevelGoal(kind, target), limit, every, hits, initial, seed)
                val b = board()
                val score = input.readLong().also { require(it >= 0) }
                val highest = input.readInt().also { require(it in maxOf(1, b.max())..1_000_000) }
                val until = input.readInt().also { require(it in 1..every) }
                val broken = input.readInt().also { require(it >= 0) }
                val turns = input.readInt().also { require(it >= 0 && (limit == null || it <= limit)) }
                val over = input.readBoolean()
                val rng = input.readLong().also { require(it in 0..0xffffffffL) }
                require(Campaign.unlocked(id, completed))
                CampaignRun(level, GameState(b, score = score, highest = highest, untilStone = until,
                    stonesBroken = broken, turns = turns, over = over, rngState = rng))
            }
            require(input.available() == 0)
            require(campaign?.outcome != RunOutcome.WON || campaign.level.id in completed)
            legacy.copy(campaign = campaign, completed = completed)
        }
    }
}
