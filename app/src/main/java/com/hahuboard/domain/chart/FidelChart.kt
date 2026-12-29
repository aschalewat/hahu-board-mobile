package com.hahuboard.domain.chart

/**
 * The Ethiopic syllabary (fidel) chart of the original HahuBoard, as immutable data.
 *
 * The chart has two blocks of [ROWS] consonant families, each with [ORDERS] vowel orders.
 * The sound keys name the recorded syllable files in `assets/audio/<key>.wav`. Letters that sound
 * alike share a key, for example ሀ, ሐ and ኀ are all `he`.
 */
object FidelChart {
    const val BLOCKS = 2
    const val ROWS = 17
    const val ORDERS = 7

    private const val VOWEL_ROW_BLOCK0 = 15
    private const val VOWEL_ROW_BLOCK1 = 1
    private const val LABIALISED_ROW = 16

    private val LEFT_GLYPHS = listOf(
        "ሀሁሂሃሄህሆ", "ለሉሊላሌልሎ", "ሐሑሒሓሔሕሖ", "መሙሚማሜምሞ", "ሰሱሲሳሴስሶ", "ረሩሪራሬርሮ",
        "ሠሡሢሣሤሥሦ", "ሸሹሺሻሼሽሾ", "ቀቁቂቃቄቅቆ", "በቡቢባቤብቦ", "ተቱቲታቴትቶ", "ቸቹቺቻቼችቾ",
        "ነኑኒናኔንኖ", "ኘኙኚኛኜኝኞ", "ኀኁኂኃኄኅኆ", "አኡኢኣኤእኦ", "ከኩኪካኬክኮ",
    )
    private val LEFT_SOUNDS = listOf(
        "he hu hi ha hea h ho", "le lu li la lea l lo", "he hu hi ha hea h ho",
        "me mu mi ma mea m mo", "se su si sa sea s so", "re ru ri ra rea r ro",
        "se su si sa sea s so", "xe xu xi xa xea x xo", "qe qu qi qa qea q qo",
        "be bu bi ba bea b bo", "te tu ti ta tea t to", "che chu chi cha chea ch cho",
        "ne nu ni na nea n no", "gne gnu gni gna gnea gn gno", "he hu hi ha hea h ho",
        "a u i aa ea e o", "ke ku ki ka kea k ko",
    )
    private val RIGHT_GLYPHS = listOf(
        "ወዉዊዋዌውዎ", "ዐዑዒዓዔዕዖ", "የዩዪያዬይዮ", "ዘዙዚዛዜዝዞ", "ዠዡዢዣዤዥዦ", "ደዱዲዳዴድዶ",
        "ጀጁጂጃጄጅጆ", "ገጉጊጋጌግጎ", "ጸጹጺጻጼጽጾ", "ጰጱጲጳጴጵጶ", "ጠጡጢጣጤጥጦ", "ጨጩጪጫጬጭጮ",
        "ፀፁፂፃፄፅፆ", "ፈፉፊፋፌፍፎ", "ቨቩቪቫቬቭቮ", "ፐፑፒፓፔፕፖ", "ሏሟሷሯሿቋቧ",
    )
    private val RIGHT_SOUNDS = listOf(
        "we wu wi wa wea w wo", "a u i aa ea e o", "ye yu yi ya yea y yo",
        "ze zu zi za zea z zo", "zhe zhu zhi zha zhea zh zho", "de du di da dea d do",
        "je ju ji ja jea j jo", "ge gu gi ga gea g go", "tse tsu tsi tsa tsea ts tso",
        "ppe ppu ppi ppa ppea pp ppo", "tte ttu tti tta ttea tt tto", "ce cu ci ca cea c co",
        "tse tsu tsi tsa tsea ts tso", "fe fu fi fa fea f fo", "ve vu vi va vea v vo",
        "pe pu pi pa pea p po", "lua mua sua rua xua qua bua",
    )

    private val grid: List<List<List<Fidel>>>
    private val all: List<Fidel>
    private val byGlyph: Map<String, Fidel>

    init {
        val glyphs = listOf(LEFT_GLYPHS, RIGHT_GLYPHS)
        val sounds = listOf(LEFT_SOUNDS, RIGHT_SOUNDS)
        grid = (0 until BLOCKS).map { block ->
            (0 until ROWS).map { row ->
                val keys = sounds[block][row].split(" ")
                (0 until ORDERS).map { order ->
                    Fidel(
                        glyph = glyphs[block][row][order].toString(),
                        soundKey = keys[order],
                        block = block,
                        row = row,
                        order = order,
                        kind = kindOf(block, row),
                    )
                }
            }
        }
        all = grid.flatten().flatten()
        byGlyph = all.associateBy { it.glyph }
    }

    private fun kindOf(block: Int, row: Int): FidelKind = when {
        (block == 0 && row == VOWEL_ROW_BLOCK0) || (block == 1 && row == VOWEL_ROW_BLOCK1) -> FidelKind.VOWEL
        block == 1 && row == LABIALISED_ROW -> FidelKind.LABIALISED
        else -> FidelKind.REGULAR
    }

    /** All letters, block by block, row by row, order by order. */
    fun all(): List<Fidel> = all

    fun at(block: Int, row: Int, order: Int): Fidel = grid[block][row][order]

    /** One chart row (seven letters). */
    fun row(block: Int, row: Int): List<Fidel> = grid[block][row]

    /** The letter for a single glyph, or `null` when the chart does not contain it. */
    fun byGlyph(glyph: String): Fidel? = byGlyph[glyph]

    fun byGlyph(glyph: Char): Fidel? = byGlyph[glyph.toString()]
}
