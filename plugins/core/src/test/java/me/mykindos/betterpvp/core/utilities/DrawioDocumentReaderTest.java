package me.mykindos.betterpvp.core.utilities;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.zip.Deflater;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * A draw.io file is read whether it holds the graph itself, a diagram written out as XML, or a diagram compressed the
 * way draw.io saves one, and the attributes the skill trees use are read off its elements.
 */
class DrawioDocumentReaderTest {

    private static final String GRAPH = "<mxGraphModel><root><mxCell id=\"0\"/><object id=\"root\" node_type=\"skill\""
            + " requires=\"a, b\" requires_0=\"c\" requires_1=\"d&#10;e\"/></root></mxGraphModel>";

    @Test
    void aBareGraphIsReadAsItIs() throws Exception {
        assertEquals("mxGraphModel", read(GRAPH).getDocumentElement().getTagName());
    }

    @Test
    void aDiagramWrittenOutAsXmlIsUnwrappedFromItsFile() throws Exception {
        final Document document = read("<mxfile><diagram id=\"page\">\n  " + GRAPH + "\n</diagram></mxfile>");

        assertEquals("mxGraphModel", document.getDocumentElement().getTagName());
        assertEquals("root", object(document).getAttribute("id"));
    }

    @Test
    void aDiagramHeldAsEscapedTextIsRead() throws Exception {
        final String escaped = GRAPH.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;");

        final Document document = read("<mxfile><diagram>" + escaped + "</diagram></mxfile>");

        assertEquals("root", object(document).getAttribute("id"));
    }

    @Test
    void aDeflatedDiagramIsInflated() throws Exception {
        assertEquals("root", object(read(mxfile(deflate(GRAPH, true)))).getAttribute("id"));
    }

    @Test
    @Disabled("CLANS-291: the raw inflate throws on zlib data, so the zlib attempt after it never runs")
    void aZlibDeflatedDiagramIsRead() throws Exception {
        assertEquals("root", object(read(mxfile(deflate(GRAPH, false)))).getAttribute("id"));
    }

    @Test
    void textThatDoesNotInflateIsRefused() {
        final String notDeflated = Base64.getEncoder().encodeToString("plainly not deflate".getBytes());

        assertThrows(Exception.class, () -> read(mxfile(notDeflated)));
    }

    @Test
    @Disabled("CLANS-291: a diagram draw.io saves compressed can't be read, since it is never URL-decoded")
    void aDiagramCompressedByDrawioIsRead() throws Exception {
        // draw.io URL-encodes the graph before deflating it, the way JavaScript's encodeURIComponent does
        final String encoded = URLEncoder.encode(GRAPH, StandardCharsets.UTF_8).replace("+", "%20");

        assertEquals("root", object(read(mxfile(deflate(encoded, true)))).getAttribute("id"));
    }

    @Test
    void attributesAreReadFromTheFirstNameThatHasOne() throws Exception {
        final Element object = object(read(GRAPH));

        assertEquals("root", DrawioDocumentReader.drawioId(object));
        assertEquals("skill", DrawioDocumentReader.nodeType(object));
        assertEquals("", DrawioDocumentReader.firstAttribute(object, "missing", "also_missing"));
    }

    @Test
    void aListAttributeIsSplitAndCarriesOnAcrossNumberedNames() throws Exception {
        final Element object = object(read(GRAPH));

        assertEquals(List.of("a", "b", "c", "d", "e"), DrawioDocumentReader.attributeValues(object, "requires"));
        assertEquals(List.of(), DrawioDocumentReader.attributeValues(object, "unlocks"));
    }

    private static Document read(String xml) throws Exception {
        return DrawioDocumentReader.parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
    }

    private static Element object(Document document) {
        return (Element) document.getElementsByTagName("object").item(0);
    }

    private static String mxfile(String diagram) {
        return "<mxfile><diagram>" + diagram + "</diagram></mxfile>";
    }

    private static String deflate(String text, boolean raw) {
        final Deflater deflater = new Deflater(Deflater.DEFAULT_COMPRESSION, raw);
        deflater.setInput(text.getBytes(StandardCharsets.UTF_8));
        deflater.finish();
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        final byte[] buffer = new byte[1024];
        while (!deflater.finished()) {
            out.write(buffer, 0, deflater.deflate(buffer));
        }
        deflater.end();
        return Base64.getEncoder().encodeToString(out.toByteArray());
    }
}
