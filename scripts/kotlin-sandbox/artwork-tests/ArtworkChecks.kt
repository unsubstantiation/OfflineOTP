// The desktop's Java2D rasteriser, exercised over the marks the app actually ships.
//
// It compiles nothing else from `:desktop` — that module needs the whole Gradle graph — but the file
// under test is self-contained once `:ui-contract` is on the classpath, and no other gate in this
// sandbox reaches it. Before finding 3 of the second-pass audit was closed, this check could not have
// existed: the file carried its own XML parser, so nothing here would have said anything about the
// parser every build now shares.
import com.fairuniversal.offlineotp.desktop.ui.VectorArtwork
import com.fairuniversal.offlineotp.ui.portable.PortableVectorDocument
import java.io.File

private var failures = 0

private fun check(what: String, condition: Boolean) {
    if (condition) {
        println("PASS  $what")
    } else {
        failures++
        println("FAIL  $what")
    }
}

private fun vector(body: String, width: Int = 100, height: Int = 100) = """
    <vector xmlns:android="http://schemas.android.com/apk/res/android"
            xmlns:aapt="http://schemas.android.com/aapt"
            android:width="100dp" android:height="100dp"
            android:viewportWidth="$width" android:viewportHeight="$height">
        $body
    </vector>
""".trimIndent()

private fun covered(image: java.awt.image.BufferedImage): Int {
    var count = 0
    for (x in 0 until image.width) for (y in 0 until image.height) {
        if (image.getRGB(x, y) ushr 24 != 0) count++
    }
    return count
}

private fun render(xml: String, size: Int = 64) = VectorArtwork.render(xml.byteInputStream(), size)

fun main(arguments: Array<String>) {
    val drawables = File(arguments.firstOrNull() ?: "app/src/main/res/drawable")

    check("a solid fill paints inside the shape and nowhere else",
        render(vector("""<path android:fillColor="#FF0000" android:pathData="M25,25 L75,25 L75,75 L25,75 Z"/>"""))
            ?.let { image ->
                val inside = java.awt.Color(image.getRGB(24, 24), true)
                inside.red == 0xFF && inside.green == 0 && inside.alpha == 0xFF &&
                    (image.getRGB(2, 2) ushr 24) == 0
            } == true)

    check("a linear gradient runs light-to-dark across the shape",
        render(vector(
            """
            <path android:pathData="M0,0 L80,0 L80,80 L0,80 Z">
                <aapt:attr name="android:fillColor">
                    <gradient android:type="linear" android:startX="0" android:startY="0"
                              android:endX="80" android:endY="0">
                        <item android:color="#FF000000" android:offset="0"/>
                        <item android:color="#FFFFFFFF" android:offset="1"/>
                    </gradient>
                </aapt:attr>
            </path>
            """
        ))?.let { image ->
            java.awt.Color(image.getRGB(20, 32), true).red < java.awt.Color(image.getRGB(44, 32), true).red
        } == true)

    check("a group's translate moves its children",
        render(vector(
            """
            <group android:translateX="10" android:translateY="10">
                <path android:pathData="M0,0 L80,0 L80,80 L0,80 Z" android:fillColor="#FFFFFFFF"/>
            </group>
            """
        ))?.let { image -> (image.getRGB(4, 4) ushr 24) == 0 && (image.getRGB(32, 32) ushr 24) != 0 } == true)

    check("a clip path keeps the left half and drops the right",
        render(vector(
            """
            <group>
                <clip-path android:pathData="M0,0 L50,0 L50,100 L0,100 Z"/>
                <path android:pathData="M0,50 L100,50" android:strokeColor="#FFFFFFFF"
                      android:strokeWidth="10" android:strokeLineCap="round"/>
            </group>
            """
        ), 48)?.let { image -> (image.getRGB(2, 24) ushr 24) != 0 && (image.getRGB(45, 24) ushr 24) == 0 } == true)

    val wide = vector(
        """<path android:fillColor="#FFFFFF" android:pathData="M0,0 L200,0 L200,100 L0,100 Z"/>""",
        width = 200, height = 100
    )
    check("a wide mark is letterboxed, not stretched",
        render(wide)?.let { image ->
            covered(image) > 0 && (image.getRGB(32, 4) ushr 24) == 0 && (image.getRGB(32, 60) ushr 24) == 0
        } == true)

    check("path data with an implicit origin, compact arc flags and relative commands reads",
        listOf(
            "H10V10H0V0z",
            "M20,12a8,8 0 00-8,8v4h16v-4a8,8 0 00-8,-8z",
            "m10,10 l20,0 l0,20 l-20,0 z",
            "M10,10 Q20,0 30,10 T50,10z",
            "M10,10 C10,20 30,20 30,10 S50,0 50,10z"
        ).all { PortableVectorDocument.parsePathData(it)?.isNotEmpty() == true })

    check("an unknown document is refused instead of drawn",
        render("<bitmap/>") == null && render("not xml at all") == null)

    check("a DOCTYPE with an external entity never reaches the parser",
        render(
            """
            <!DOCTYPE vector [<!ENTITY leak SYSTEM "file:///etc/passwd">]>
            <vector android:viewportWidth="10" android:viewportHeight="10"
                xmlns:android="http://schemas.android.com/apk/res/android">
                <path android:fillColor="#FFFFFF" android:pathData="&leak;"/>
            </vector>
            """
        ) == null)

    val oversized = vector("""<path android:fillColor="#FFFFFF" android:pathData="M0,0 L10,0 L10,10 Z"/>""") +
        " ".repeat(PortableVectorDocument.MAX_VECTOR_XML_CHARS)
    check("a document over the shared 256 KiB bound is refused", render(oversized) == null)

    // Every bundled mark, at the size the desktop cache stores: the reader the three builds share has
    // to accept every one of them, and the desktop's rasteriser has to draw something.
    val marks = drawables.listFiles { file -> file.name.startsWith("thumb_") && file.name.endsWith(".xml") }
        ?.sortedBy { it.name }.orEmpty()
    val blank = ArrayList<String>()
    var unparsed = 0
    for (mark in marks) {
        val image = mark.inputStream().use { VectorArtwork.render(it, 96) }
        if (image == null) {
            unparsed++
            continue
        }
        if (covered(image) == 0) blank.add(mark.name)
    }
    check("all ${marks.size} bundled marks parse and rasterise (${unparsed} unparsed)", unparsed == 0 && marks.isNotEmpty())
    check("none of them renders empty (${blank.size} blank)", blank.isEmpty())

    if (failures > 0) {
        println("$failures artwork checks failed")
        kotlin.system.exitProcess(1)
    }
    println("All artwork checks passed.")
}
