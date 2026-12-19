package com.ygobd.fusionassistant

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import androidx.core.content.pm.PackageInfoCompat
import java.io.File

/**
 * Acceso a la base de datos de fusiones incluida en los assets.
 *
 * El fichero se copia una sola vez a almacenamiento interno y se abre en
 * modo lectura. Todo es offline.
 */
object Db {

    const val GAME_ALL = "ALL"
    const val GAME_YFM = "YFM"
    const val GAME_FL = "FL"

    private const val ASSET_NAME = "fusion.db"
    private const val DB_NAME = "fusion.db"

    @Volatile
    private var db: SQLiteDatabase? = null

    /**
     * Copia el asset la primera vez (y cada vez que cambia la versión de la app,
     * para que una base de datos actualizada reemplace a la anterior) y abre la base.
     */
    @Synchronized
    fun init(context: Context) {
        if (db != null) return
        val out = File(context.filesDir, DB_NAME)
        val prefs = context.getSharedPreferences("db_meta", Context.MODE_PRIVATE)
        val appVersion = try {
            PackageInfoCompat.getLongVersionCode(
                context.packageManager.getPackageInfo(context.packageName, 0)
            )
        } catch (_: Throwable) {
            0L
        }
        val stale = prefs.getLong("copied_version", -1L) != appVersion
        if (!out.exists() || out.length() == 0L || stale) {
            val tmp = File(context.filesDir, "$DB_NAME.tmp")
            context.assets.open(ASSET_NAME).use { input ->
                tmp.outputStream().use { output -> input.copyTo(output) }
            }
            if (out.exists()) out.delete()
            tmp.renameTo(out)
            prefs.edit().putLong("copied_version", appVersion).apply()
        }
        db = SQLiteDatabase.openDatabase(out.path, null, SQLiteDatabase.OPEN_READONLY)
    }

    private fun q(): SQLiteDatabase = db ?: error("Db.init() no fue llamado")

    // ------------------------------------------------------------------
    //  Busqueda
    // ------------------------------------------------------------------

    /** Filtro SQL por juego; siempre seguro porque [game] es una constante. */
    private fun gameCond(game: String, column: String = "games"): String = when (game) {
        GAME_YFM -> " AND $column LIKE '%YFM%'"
        GAME_FL -> " AND $column LIKE '%FL%'"
        else -> ""
    }

    private const val CARD_COLS =
        "id,name,games,type,attribute,level,attack,defense,password,img"

    private fun cursorToLite(c: Cursor) = CardLite(
        id = c.int("id") ?: 0,
        name = c.str("name") ?: "",
        games = c.str("games") ?: "",
        type = c.str("type"),
        attribute = c.str("attribute"),
        level = c.int("level"),
        attack = c.int("attack"),
        defense = c.int("defense"),
        password = c.str("password"),
        img = c.str("img")
    )

    private fun escapeLike(s: String) =
        s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

    /** Busca por nombre (contiene / empieza por) o por contrasena. */
    fun searchCards(query: String, game: String, limit: Int = 120): List<CardLite> {
        val q = query.trim()
        if (q.isEmpty()) {
            val sql = "SELECT $CARD_COLS FROM cards WHERE 1=1${gameCond(game)}" +
                    " ORDER BY name COLLATE NOCASE LIMIT ?"
            return qq(sql, arrayOf(limit.toString()))
        }
        val esc = escapeLike(q).lowercase()
        // La contraseña se acepta con o sin guiones o espacios (p. ej. 8963-1139).
        val pwd = escapeLike(q.replace("-", "").replace(" ", ""))
        val pwdRaw = q.replace("-", "").replace(" ", "")
        val sql = """
            SELECT $CARD_COLS FROM cards
             WHERE (name_key LIKE ? ESCAPE '\' OR name_key LIKE ? ESCAPE '\'
                    OR password LIKE ? ESCAPE '\' OR password = ?)
                   ${gameCond(game)}
             ORDER BY CASE WHEN name_key = ? THEN 0
                           WHEN name_key LIKE ? ESCAPE '\' THEN 1
                           WHEN password = ? THEN 2
                           ELSE 3 END,
                      LENGTH(name), name COLLATE NOCASE
             LIMIT ?
        """.trimIndent()
        return qq(
            sql, arrayOf(
                "%$esc%", "$esc%", "$pwd%", pwdRaw,
                esc, "$esc%", pwdRaw,
                limit.toString()
            )
        )
    }

    fun card(id: Int): CardFull? {
        val sql = "SELECT $CARD_COLS,description,star1,star2 FROM cards WHERE id=?"
        q().rawQuery(sql, arrayOf(id.toString())).use { c ->
            if (!c.moveToFirst()) return null
            return CardFull(
                id = c.int("id") ?: 0,
                name = c.str("name") ?: "",
                games = c.str("games") ?: "",
                type = c.str("type"),
                attribute = c.str("attribute"),
                level = c.int("level"),
                attack = c.int("attack"),
                defense = c.int("defense"),
                star1 = c.str("star1"),
                star2 = c.str("star2"),
                password = c.str("password"),
                description = c.str("description"),
                img = c.str("img")
            )
        }
    }

    fun cardsByIds(ids: List<Int>): List<CardLite> {
        if (ids.isEmpty()) return emptyList()
        val ph = ids.joinToString(",") { "?" }
        val map = HashMap<Int, CardLite>()
        q().rawQuery(
            "SELECT $CARD_COLS FROM cards WHERE id IN ($ph)",
            ids.map { it.toString() }.toTypedArray()
        ).use { c ->
            while (c.moveToNext()) {
                val card = cursorToLite(c)
                map[card.id] = card
            }
        }
        return ids.mapNotNull { map[it] }
    }

    /** Variantes YFM/FL de una misma carta (para comparar estadisticas). */
    fun variants(canonicalId: Int): List<Variant> {
        val sql = """
            SELECT id,game,type,attribute,level,attack,defense,star1,star2,password,description
              FROM variants WHERE canonical=?
             ORDER BY CASE WHEN game='YFM' THEN 0 ELSE 1 END
        """.trimIndent()
        val out = ArrayList<Variant>()
        q().rawQuery(sql, arrayOf(canonicalId.toString())).use { c ->
            while (c.moveToNext()) {
                out.add(
                    Variant(
                        id = c.int("id") ?: 0,
                        game = c.str("game") ?: "",
                        type = c.str("type"),
                        attribute = c.str("attribute"),
                        level = c.int("level"),
                        attack = c.int("attack"),
                        defense = c.int("defense"),
                        star1 = c.str("star1"),
                        star2 = c.str("star2"),
                        password = c.str("password"),
                        description = c.str("description")
                    )
                )
            }
        }
        return out
    }

    // ------------------------------------------------------------------
    //  Fusiones
    // ------------------------------------------------------------------

    private fun gameFilterClause(game: String, alias: String = "f"): String = when (game) {
        GAME_YFM -> " AND $alias.games LIKE '%YFM%'"
        GAME_FL -> " AND $alias.games LIKE '%FL%'"
        else -> ""
    }

    fun countFusionsOf(cardId: Int, game: String): Int {
        val sql = "SELECT COUNT(*) FROM fusions f WHERE (f.m1=? OR f.m2=?)" +
                gameFilterClause(game)
        q().rawQuery(sql, arrayOf(cardId.toString(), cardId.toString())).use { c ->
            return if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    /** Fusiones en las que participa [cardId], con el resultado. */
    fun fusionsOf(cardId: Int, game: String, limit: Int, offset: Int): List<FusionOf> {
        val sql = """
            SELECT f.games AS fgames,
                   o.id AS o_id, o.name AS o_name, o.games AS o_games, o.type AS o_type,
                   o.attribute AS o_attribute, o.level AS o_level, o.attack AS o_attack,
                   o.defense AS o_defense, o.password AS o_password, o.img AS o_img,
                   r.id AS r_id, r.name AS r_name, r.games AS r_games, r.type AS r_type,
                   r.attribute AS r_attribute, r.level AS r_level, r.attack AS r_attack,
                   r.defense AS r_defense, r.password AS r_password, r.img AS r_img
              FROM fusions f
              JOIN cards o ON o.id = CASE WHEN f.m1 = ? THEN f.m2 ELSE f.m1 END
              JOIN cards r ON r.id = f.result
             WHERE (f.m1 = ? OR f.m2 = ?)${gameFilterClause(game)}
             ORDER BY r.name COLLATE NOCASE, o.name COLLATE NOCASE
             LIMIT ? OFFSET ?
        """.trimIndent()
        val out = ArrayList<FusionOf>()
        q().rawQuery(
            sql,
            arrayOf(cardId.toString(), cardId.toString(), cardId.toString(), limit.toString(), offset.toString())
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    FusionOf(
                        other = lite(c, "o"),
                        result = lite(c, "r"),
                        games = c.str("fgames") ?: ""
                    )
                )
            }
        }
        return out
    }

    fun countWaysToMake(cardId: Int, game: String): Int {
        val sql = "SELECT COUNT(*) FROM fusions f WHERE f.result=?" + gameFilterClause(game)
        q().rawQuery(sql, arrayOf(cardId.toString())).use { c ->
            return if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    /** Combinaciones de materiales que producen [cardId]. */
    fun waysToMake(cardId: Int, game: String, limit: Int, offset: Int): List<WayToMake> {
        val sql = """
            SELECT f.games AS fgames,
                   a.id AS a_id, a.name AS a_name, a.games AS a_games, a.type AS a_type,
                   a.attribute AS a_attribute, a.level AS a_level, a.attack AS a_attack,
                   a.defense AS a_defense, a.password AS a_password, a.img AS a_img,
                   b.id AS b_id, b.name AS b_name, b.games AS b_games, b.type AS b_type,
                   b.attribute AS b_attribute, b.level AS b_level, b.attack AS b_attack,
                   b.defense AS b_defense, b.password AS b_password, b.img AS b_img
              FROM fusions f
              JOIN cards a ON a.id = f.m1
              JOIN cards b ON b.id = f.m2
             WHERE f.result = ?${gameFilterClause(game)}
             ORDER BY a.name COLLATE NOCASE, b.name COLLATE NOCASE
             LIMIT ? OFFSET ?
        """.trimIndent()
        val out = ArrayList<WayToMake>()
        q().rawQuery(sql, arrayOf(cardId.toString(), limit.toString(), offset.toString())).use { c ->
            while (c.moveToNext()) {
                out.add(WayToMake(a = lite(c, "a"), b = lite(c, "b"), games = c.str("fgames") ?: ""))
            }
        }
        return out
    }

    /** Todas las fusiones entre las cartas proporcionadas. */
    fun combo(ids: List<Int>, game: String, limit: Int = 4000): List<ComboHit> {
        if (ids.size < 2) return emptyList()

        val distinctIds = ids.distinct()
        val ph = distinctIds.joinToString(",") { "?" }
        val sql = """
            SELECT f.games AS fgames,
                   a.id AS a_id, a.name AS a_name, a.games AS a_games, a.type AS a_type,
                   a.attribute AS a_attribute, a.level AS a_level, a.attack AS a_attack,
                   a.defense AS a_defense, a.password AS a_password, a.img AS a_img,
                   b.id AS b_id, b.name AS b_name, b.games AS b_games, b.type AS b_type,
                   b.attribute AS b_attribute, b.level AS b_level, b.attack AS b_attack,
                   b.defense AS b_defense, b.password AS b_password, b.img AS b_img,
                   r.id AS r_id, r.name AS r_name, r.games AS r_games, r.type AS r_type,
                   r.attribute AS r_attribute, r.level AS r_level, r.attack AS r_attack,
                   r.defense AS r_defense, r.password AS r_password, r.img AS r_img
              FROM fusions f
              JOIN cards a ON a.id = f.m1
              JOIN cards b ON b.id = f.m2
              JOIN cards r ON r.id = f.result
             WHERE f.m1 IN ($ph) AND f.m2 IN ($ph)${gameFilterClause(game)}
             ORDER BY r.name COLLATE NOCASE
             LIMIT $limit
        """.trimIndent()

        val argList = distinctIds.map { it.toString() }
        val args = (argList + argList).toTypedArray()
        val results = ArrayList<ComboHit>()

        q().rawQuery(sql, args).use { c ->
            while (c.moveToNext()) {
                val m1 = c.getInt(c.getColumnIndexOrThrow("a_id"))
                val m2 = c.getInt(c.getColumnIndexOrThrow("b_id"))

                // Encontrar todos los pares de indices que pueden formar esta fusion
                val pairs = ArrayList<Pair<Int, Int>>()
                for (i in ids.indices) {
                    for (j in i + 1 until ids.size) {
                        if ((ids[i] == m1 && ids[j] == m2) || (ids[i] == m2 && ids[j] == m1)) {
                            pairs.add(i to j)
                        }
                    }
                }

                if (pairs.isNotEmpty()) {
                    results.add(
                        ComboHit(
                            a = lite(c, "a"),
                            b = lite(c, "b"),
                            result = lite(c, "r"),
                            games = c.str("fgames") ?: "",
                            componentIndices = listOf(pairs[0].first, pairs[0].second)
                        )
                    )
                }
            }
        }

        return results
    }

    /** Cuantas de las combinaciones posibles entre [ids] tienen fusion. */
    fun countComboPairs(ids: List<Int>, game: String): Int {
        if (ids.size < 2) return 0
        val ph = ids.joinToString(",") { "?" }
        val sql = "SELECT COUNT(*) FROM fusions f WHERE f.m1 IN ($ph) AND f.m2 IN ($ph)" +
                gameFilterClause(game)
        q().rawQuery(sql, (ids + ids).map { it.toString() }.toTypedArray()).use { c ->
            return if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    /** Equipos: (esta carta equipa a, esta carta es equipada por). */
    fun equips(cardId: Int): Pair<List<CardLite>, List<CardLite>> {
        val gives = qq(
            "SELECT c.$CARD_COLS FROM equipping e JOIN cards c ON c.id=e.equipped" +
                    " WHERE e.equip=? ORDER BY c.name COLLATE NOCASE",
            arrayOf(cardId.toString())
        )
        val takes = qq(
            "SELECT c.$CARD_COLS FROM equipping e JOIN cards c ON c.id=e.equip" +
                    " WHERE e.equipped=? ORDER BY c.name COLLATE NOCASE",
            arrayOf(cardId.toString())
        )
        return gives to takes
    }

    fun meta(): Map<String, String> {
        val out = HashMap<String, String>()
        q().rawQuery("SELECT k,v FROM meta", null).use { c ->
            while (c.moveToNext()) out[c.getString(0)] = c.getString(1)
        }
        return out
    }

    // ------------------------------------------------------------------
    //  Utilidades internas
    // ------------------------------------------------------------------

    private fun lite(c: Cursor, p: String) = CardLite(
        id = c.int("${p}_id") ?: 0,
        name = c.str("${p}_name") ?: "",
        games = c.str("${p}_games") ?: "",
        type = c.str("${p}_type"),
        attribute = c.str("${p}_attribute"),
        level = c.int("${p}_level"),
        attack = c.int("${p}_attack"),
        defense = c.int("${p}_defense"),
        password = c.str("${p}_password"),
        img = c.str("${p}_img")
    )

    private fun qq(sql: String, args: Array<String>): List<CardLite> {
        val out = ArrayList<CardLite>()
        q().rawQuery(sql, args).use { c ->
            while (c.moveToNext()) out.add(cursorToLite(c))
        }
        return out
    }
}

private fun Cursor.str(name: String): String? {
    val i = getColumnIndex(name)
    if (i < 0 || isNull(i)) return null
    return getString(i)
}

private fun Cursor.int(name: String): Int? {
    val i = getColumnIndex(name)
    if (i < 0 || isNull(i)) return null
    return getInt(i)
}
