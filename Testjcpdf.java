/* Uses every function in Jcpdf. Mirrors cpdflibtest.c in cpdflib-source, so
 * that the outputs may be compared (see ./differ). */
import com.coherentpdf.Jcpdf;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Locale;

public class Testjcpdf
{
    static final String manual = "testinputs/cpdflibmanual.pdf";
    static final String logopdf = "testinputs/logo.pdf";
    static final String hellopdf = "testinputs/hello.pdf";

    /* Created in the PDF/UA tests of chapter 17, used in chapter 20. */
    static Jcpdf.Pdf ua1;
    static Jcpdf.Pdf ua2;

    /* Print, as C's printf does, regardless of locale. */
    static void p(String format, Object... args)
    {
        System.out.print(String.format(Locale.ROOT, format, args));
    }

    static int i(boolean b) { return b ? 1 : 0; }

    static String str(byte[] data)
    {
        return new String(data, StandardCharsets.UTF_8);
    }

    static byte[] readFile(String filename)
    {
        try
        {
            return Files.readAllBytes(Paths.get(filename));
        }
        catch (IOException e)
        {
            throw new RuntimeException(e);
        }
    }

    interface Thunk { void run() throws Jcpdf.CpdfError; }

    /* Call f, which should fail, printing the error as cpdflibtest.c does. */
    static void error(Thunk f, boolean expected)
    {
        try
        {
            f.run();
        }
        catch (Jcpdf.CpdfError e)
        {
            if (expected) System.out.print("(expected error) ");
            System.out.println("(1 | " + e.getMessage() + ")");
        }
    }

    static void chapter0(Jcpdf jcpdf) throws Jcpdf.CpdfError
    {
        System.out.println("***** CHAPTER 0. Preliminaries");
        System.out.println("---cpdf_startup()");
        jcpdf.startup();
        System.out.println("---cpdf_version()");
        p("version = %s\n", jcpdf.version());
        System.out.println("---cpdf_setFast()");
        jcpdf.setFast();
        System.out.println("---cpdf_setSlow()");
        jcpdf.setSlow();
        System.out.println("---cpdf_embedStd14()");
        jcpdf.embedStd14(true);
        System.out.println("---cpdf_embedStd14Dir()");
        jcpdf.embedStd14Dir("fonts");
        System.out.println("---cpdf_JSONUTF8()");
        jcpdf.JSONUTF8(true);
        System.out.println("---cpdf_clearError()");
    }

    static void chapter1(Jcpdf jcpdf) throws Jcpdf.CpdfError
    {
        System.out.println("***** CHAPTER 1. Basics");
        System.out.println("---cpdf_fromFile()");
        Jcpdf.Pdf f = jcpdf.fromFile(manual, "");
        System.out.println("---cpdf_fromFileLazy()");
        Jcpdf.Pdf f2 = jcpdf.fromFileLazy(manual, "");
        System.out.println("---cpdf_toMemory()");
        byte[] buf = jcpdf.toMemory(f, false, false);
        System.out.println("---cpdf_fromMemory()");
        Jcpdf.Pdf frommem = jcpdf.fromMemory(buf, "");
        jcpdf.toFile(frommem, "testoutputs/01fromMemory.pdf", false, false);
        System.out.println("---cpdf_fromMemoryLazy()");
        Jcpdf.Pdf frommemlazy = jcpdf.fromMemoryLazy(buf, "");
        jcpdf.toFile(frommemlazy, "testoutputs/01fromMemoryLazy.pdf", false, false);
        f.close();
        jcpdf.replacePdf(f2, frommem);
        System.out.println("---cpdf_enumeratePDFs()");
        p("There are %d PDFs\n", jcpdf.enumeratePDFs().length);
        System.out.println("---cpdf_ptOfIn()");
        p("One inch is %f points\n", jcpdf.ptOfIn(1.0));
        System.out.println("---cpdf_ptOfCm()");
        p("One centimetre is %f points\n", jcpdf.ptOfCm(1.0));
        System.out.println("---cpdf_ptOfMm()");
        p("One millimetre is %f points\n", jcpdf.ptOfMm(1.0));
        System.out.println("---cpdf_inOfPt()");
        p("One point is %f inches\n", jcpdf.inOfPt(1.0));
        System.out.println("---cpdf_cmOfPt()");
        p("One point is %f centimetres\n", jcpdf.cmOfPt(1.0));
        System.out.println("---cpdf_mmOfPt()");
        p("One point is %f millimetres\n", jcpdf.mmOfPt(1.0));
        System.out.println("---cpdf_parsePagespec()");
        int[] pages = jcpdf.parsePagespec(f2, "1-3,end");
        System.out.print("1-3,end is");
        for (int x = 0; x < pages.length; x++) p(" %d", pages[x]);
        System.out.println();
        System.out.println("---cpdf_validatePagespec()");
        p("Validating 1-3,end: %d\n", i(jcpdf.validatePagespec("1-3,end")));
        p("Validating 1-3,,: %d\n", i(jcpdf.validatePagespec("1-3,,")));
        System.out.println("---cpdf_pages()");
        p("Pages = %d\n", jcpdf.pages(f2));
        System.out.println("---cpdf_pagesFast()");
        p("Pages = %d\n", jcpdf.pagesFast("", manual));
        System.out.println("---cpdf_toFile()");
        Jcpdf.Pdf fout = jcpdf.fromFile(manual, "");
        jcpdf.toFile(fout, "testoutputs/01tofile.pdf", false, false);
        System.out.println("---cpdf_toFile() linearized");
        jcpdf.toFile(fout, "testoutputs/01tofilelinearized.pdf", true, false);
        p("islinearized:%d\n", i(jcpdf.isLinearized("testoutputs/01tofilelinearized.pdf")));
        System.out.println("---cpdf_toMemory() linearized");
        byte[] linbuf = jcpdf.toMemory(fout, true, false);
        try (Jcpdf.Pdf linpdf = jcpdf.fromMemory(linbuf, ""))
        {
            p("Pages = %d\n", jcpdf.pages(linpdf));
        }
        System.out.println("---cpdf_toFileEncrypted() linearized");
        try (Jcpdf.Pdf linenc = jcpdf.fromFile(manual, ""))
        {
            jcpdf.toFileEncrypted(linenc, Jcpdf.aes256bitisotrue, new int[] {Jcpdf.noEdit},
                                  "owner", "user", true, false,
                                  "testoutputs/01tofilelinearizedencrypted.pdf");
            p("islinearized:%d\n", i(jcpdf.isLinearized("testoutputs/01tofilelinearizedencrypted.pdf")));
        }
        System.out.println("---cpdf_toFileExt()");
        jcpdf.toFileExt(fout, "testoutputs/01tofileext.pdf", false, true, true, true, true);
        f2.close();
        fout.close();
        Jcpdf.Pdf f3 = jcpdf.fromFile(manual, "");
        System.out.println("---cpdf_isEncrypted()");
        p("isencrypted:%d\n", i(jcpdf.isEncrypted(f3)));
        System.out.println("---cpdf_isLinearized()");
        p("islinearized:%d\n", i(jcpdf.isLinearized(manual)));
        System.out.println("---cpdf_hasObjectStreams()");
        p("hasObjectStreams:%d\n", i(jcpdf.hasObjectStreams(f3)));
        System.out.println("---cpdf_id1()");
        p("id1:%s\n", jcpdf.id1(f3));
        System.out.println("---cpdf_id2()");
        p("id2:%s\n", jcpdf.id2(f3));
        System.out.println("---cpdf_hasAcroForm()");
        p("hasAcroForm:%d\n", i(jcpdf.hasAcroForm(f3)));
        System.out.println("---cpdf_getSubformats()");
        String[] subs = jcpdf.getSubformats(f3);
        p("n subformats: %d\n", subs.length);
        for (String s : subs) p("Subformat: %s\n", s);
        int[] permissions = new int[] {Jcpdf.noEdit};
        System.out.println("---cpdf_toFileEncrypted()");
        jcpdf.toFileEncrypted(f3, Jcpdf.pdf40bit, permissions, "owner", "user", false, false,
                              "testoutputs/01encrypted.pdf");
        System.out.println("---cpdf_toFileEncryptedExt()");
        jcpdf.toFileEncryptedExt(f3, Jcpdf.pdf40bit, permissions, "owner", "user", false, false,
                                 true, true, true, "testoutputs/01encryptedext.pdf");
        f3.close();
        try (Jcpdf.Pdf pdfenc = jcpdf.fromFile("testoutputs/01encrypted.pdf", "user");
             Jcpdf.Pdf pdfenc3 = jcpdf.fromFile("testoutputs/01encrypted.pdf", ""))
        {
            System.out.println("---cpdf_hasPermission()");
            p("Haspermission %d, %d\n", i(jcpdf.hasPermission(pdfenc, Jcpdf.noEdit)),
              i(jcpdf.hasPermission(pdfenc, Jcpdf.noCopy)));
            System.out.println("---cpdf_encryptionKind()");
            p("encryption kind is %d\n", jcpdf.encryptionKind(pdfenc));
            System.out.println("---cpdf_decryptPdf()");
            jcpdf.decryptPdf(pdfenc, "user");
            System.out.println("---cpdf_decryptPdfOwner()");
            jcpdf.decryptPdfOwner(pdfenc3, "owner");
        }
        frommemlazy.close();
        jcpdf.fromMemoryLazyRelease(buf);
    }

    static void chapter2(Jcpdf jcpdf) throws Jcpdf.CpdfError
    {
        System.out.println("***** CHAPTER 2. Merging and Splitting");
        try (Jcpdf.Pdf mergepdf = jcpdf.fromFile(manual, ""))
        {
            Jcpdf.Pdf[] pdfs = new Jcpdf.Pdf[] {mergepdf, mergepdf, mergepdf};
            System.out.println("---cpdf_mergeSimple()");
            try (Jcpdf.Pdf merged = jcpdf.mergeSimple(pdfs))
            {
                jcpdf.toFile(merged, "testoutputs/02merged.pdf", false, false);
            }
            System.out.println("---cpdf_merge()");
            try (Jcpdf.Pdf merged2 = jcpdf.merge(pdfs, false, false))
            {
                jcpdf.toFile(merged2, "testoutputs/02merged2.pdf", false, false);
            }
            System.out.println("---cpdf_mergeSame()");
            try (Jcpdf.Pdf merged3 = jcpdf.mergeSame(pdfs, false, false, new String[] {"all", "all", "all"}))
            {
                jcpdf.toFile(merged3, "testoutputs/02merged3.pdf", false, false);
            }
            System.out.println("---cpdf_selectPages()");
            try (Jcpdf.Pdf selected = jcpdf.selectPages(mergepdf, "1-3"))
            {
                jcpdf.toFile(selected, "testoutputs/02selected.pdf", false, false);
            }
        }
        System.out.println("---cpdf_splitOnBookmarks()");
        try (Jcpdf.Pdf splitpdf = jcpdf.fromFile(manual, ""))
        {
            Jcpdf.Pdf[] splits = jcpdf.splitOnBookmarks(splitpdf, 0);
            p("Split into %d documents\n", splits.length);
            for (int x = 0; x < splits.length; x++)
            {
                if (x < 3) p("Document %d has %d pages\n", x, jcpdf.pages(splits[x]));
                splits[x].close();
            }
        }
    }

    static void chapter3(Jcpdf jcpdf) throws Jcpdf.CpdfError
    {
        System.out.println("***** CHAPTER 3. Pages");
        String r3 = "all";
        Jcpdf.Pdf[] p = new Jcpdf.Pdf[20];
        for (int x = 1; x < 20; x++) p[x] = jcpdf.fromFile(manual, "");
        System.out.println("---cpdf_scalePages()");
        jcpdf.scalePages(p[1], r3, 1.5, 1.8);
        jcpdf.toFile(p[1], "testoutputs/03scalepages.pdf", false, false);
        System.out.println("---cpdf_scaleToFit()");
        jcpdf.scaleToFit(p[2], r3, 1.5, 1.8, 0.9, 0);
        jcpdf.toFile(p[2], "testoutputs/03scaletofit.pdf", false, false);
        System.out.println("---cpdf_scaleToFitPaper()");
        jcpdf.scaleToFitPaper(p[3], r3, Jcpdf.a4portrait, 0.8, 0);
        jcpdf.toFile(p[3], "testoutputs/03scaletofitpaper.pdf", false, false);
        System.out.println("---cpdf_scaleToFitPaper() with rotation");
        try (Jcpdf.Pdf rotatepdf = jcpdf.fromFile(manual, ""))
        {
            jcpdf.scaleToFitPaper(rotatepdf, r3, Jcpdf.a4landscape, 1.0, 90);
            jcpdf.toFile(rotatepdf, "testoutputs/03scaletofitrotate.pdf", false, false);
            p("Page 1 rotation is now %d\n", jcpdf.getPageRotation(rotatepdf, 1));
            System.out.println("---cpdf_scaleToFit() with a bad rotation");
            error(() -> jcpdf.scaleToFit(rotatepdf, r3, 100, 100, 1.0, 45), false);
        }
        System.out.println("---cpdf_scaleContents()");
        jcpdf.scaleContents(p[4], r3, Jcpdf.topLeft, 20, 20, 2.0);
        jcpdf.toFile(p[4], "testoutputs/03scalecontents.pdf", false, false);
        System.out.println("---cpdf_shiftContents()");
        jcpdf.shiftContents(p[5], r3, 1.5, 1.25);
        jcpdf.toFile(p[5], "testoutputs/03shiftcontents.pdf", false, false);
        System.out.println("---cpdf_shiftBoxes()");
        jcpdf.shiftBoxes(p[5], r3, 100, 100);
        jcpdf.toFile(p[5], "testoutputs/03shiftboxes.pdf", false, false);
        System.out.println("---cpdf_rotate()");
        jcpdf.rotate(p[6], r3, 90);
        jcpdf.toFile(p[6], "testoutputs/03rotate.pdf", false, false);
        System.out.println("---cpdf_rotateBy()");
        jcpdf.rotateBy(p[7], r3, 90);
        jcpdf.toFile(p[7], "testoutputs/03rotateby.pdf", false, false);
        System.out.println("---cpdf_rotateContents()");
        jcpdf.rotateContents(p[8], r3, 35.0);
        jcpdf.toFile(p[8], "testoutputs/03rotatecontents.pdf", false, false);
        System.out.println("---cpdf_upright()");
        jcpdf.upright(p[9], r3);
        jcpdf.toFile(p[9], "testoutputs/03upright.pdf", false, false);
        System.out.println("---cpdf_hFlip()");
        jcpdf.hFlip(p[10], r3);
        jcpdf.toFile(p[10], "testoutputs/03hflip.pdf", false, false);
        System.out.println("---cpdf_vFlip()");
        jcpdf.vFlip(p[11], r3);
        jcpdf.toFile(p[11], "testoutputs/03vflip.pdf", false, false);
        System.out.println("---cpdf_crop()");
        jcpdf.crop(p[12], r3, 0.0, 0.0, 400.0, 500.0);
        jcpdf.toFile(p[12], "testoutputs/03crop.pdf", false, false);
        System.out.println("---cpdf_trimMarks()");
        jcpdf.trimMarks(p[13], r3);
        jcpdf.toFile(p[13], "testoutputs/03trim_marks.pdf", false, false);
        System.out.println("---cpdf_showBoxes()");
        jcpdf.showBoxes(p[14], r3);
        jcpdf.toFile(p[14], "testoutputs/03show_boxes.pdf", false, false);
        System.out.println("---cpdf_hardBox()");
        jcpdf.hardBox(p[15], r3, "/MediaBox");
        jcpdf.toFile(p[15], "testoutputs/03hard_box.pdf", false, false);
        System.out.println("---cpdf_copyBox()");
        try (Jcpdf.Pdf copyboxpdf = jcpdf.fromFile(manual, ""))
        {
            jcpdf.setCropBox(copyboxpdf, r3, 50, 400, 50, 400);
            jcpdf.copyBox(copyboxpdf, r3, "/CropBox", "/TrimBox", false);
            double[] t = new double[4];
            jcpdf.getTrimBox(copyboxpdf, 1, t);
            p("Trim box is now %f %f %f %f\n", t[0], t[1], t[2], t[3]);
            jcpdf.toFile(copyboxpdf, "testoutputs/03copybox.pdf", false, false);
        }
        System.out.println("---cpdf_removeCrop()");
        jcpdf.removeCrop(p[16], r3);
        jcpdf.toFile(p[16], "testoutputs/03remove_crop.pdf", false, false);
        System.out.println("---cpdf_removeTrim()");
        jcpdf.removeTrim(p[17], r3);
        jcpdf.toFile(p[17], "testoutputs/03remove_trim.pdf", false, false);
        System.out.println("---cpdf_removeArt()");
        jcpdf.removeArt(p[18], r3);
        jcpdf.toFile(p[18], "testoutputs/03remove_art.pdf", false, false);
        System.out.println("---cpdf_removeBleed()");
        jcpdf.removeBleed(p[19], r3);
        jcpdf.toFile(p[19], "testoutputs/03remove_bleed.pdf", false, false);
        for (int x = 1; x < 20; x++) p[x].close();
    }

    static void chapter5(Jcpdf jcpdf) throws Jcpdf.CpdfError
    {
        System.out.println("***** CHAPTER 5. Compression");
        try (Jcpdf.Pdf tocompress = jcpdf.fromFile(manual, ""))
        {
            System.out.println("---cpdf_compress()");
            jcpdf.compress(tocompress);
            jcpdf.toFile(tocompress, "testoutputs/05compressed.pdf", false, false);
            System.out.println("---cpdf_decompress()");
            jcpdf.decompress(tocompress);
            jcpdf.toFile(tocompress, "testoutputs/05decompressed.pdf", false, false);
            System.out.println("---cpdf_squeezeInMemory()");
            jcpdf.squeezeInMemory(tocompress);
            jcpdf.toFile(tocompress, "testoutputs/05squeezedinmemory.pdf", false, false);
        }
    }

    static void chapter6(Jcpdf jcpdf) throws Jcpdf.CpdfError
    {
        System.out.println("***** CHAPTER 6. Bookmarks");
        try (Jcpdf.Pdf markspdf = jcpdf.fromFile(manual, ""))
        {
            System.out.println("---cpdf_getBookmarks()");
            Jcpdf.Bookmark[] marks = jcpdf.getBookmarks(markspdf);
            p("There are %d bookmarks\n", marks.length);
            for (int x = 0; x < 1; x++)
                p("Bookmark at level %d points to page %d and has text \"%s\" and open %d\n",
                  marks[x].level, marks[x].page, marks[x].text, i(marks[x].open));
            System.out.println("---cpdf_setBookmarks()");
            jcpdf.setBookmarks(markspdf, new Jcpdf.Bookmark[] {new Jcpdf.Bookmark(0, 20, "New bookmark!", true)});
            jcpdf.toFile(markspdf, "testoutputs/06newmarks.pdf", false, false);
        }
        System.out.println("---cpdf_getBookmarksJSON()");
        try (Jcpdf.Pdf marksjson = jcpdf.fromFile(manual, "");
             Jcpdf.Pdf tocfile = jcpdf.fromFile(manual, ""))
        {
            byte[] marksdata = jcpdf.getBookmarksJSON(marksjson, false);
            p("Contains %d bytes of data\n", marksdata.length);
            System.out.println("---cpdf_setBookmarksJSON()");
            jcpdf.setBookmarksJSON(marksjson, marksdata);
            jcpdf.toFile(marksjson, "testoutputs/06jsonmarks.pdf", false, false);
            System.out.println("---cpdf_tableOfContents()");
            jcpdf.loadFont("A", "testinputs/NotoSans-Black.ttf");
            jcpdf.tableOfContents(tocfile, "A", 12.0, "Table of Contents", false, true);
            jcpdf.toFile(tocfile, "testoutputs/06toc.pdf", false, false);
            System.out.println("---cpdf_bookmarksOpenToLevel()");
            jcpdf.bookmarksOpenToLevel(tocfile, 1);
            Jcpdf.Bookmark[] opened = jcpdf.getBookmarks(tocfile);
            int n_open = 0;
            for (Jcpdf.Bookmark m : opened) if (m.open) n_open++;
            p("%d of %d bookmarks are now open\n", n_open, opened.length);
        }
    }

    static void chapter8(Jcpdf jcpdf) throws Jcpdf.CpdfError
    {
        System.out.println("***** CHAPTER 8. Logos, Watermarks and Stamps");
        try (Jcpdf.Pdf textfile = jcpdf.fromFile(manual, ""))
        {
            jcpdf.loadFont("A", "testinputs/NotoSans-Black.ttf");
            System.out.println("---cpdf_addText()");
            jcpdf.addText(false,                    /* Just get metrics, don't add text */
                          textfile,                 /* pdf */
                          "all",                    /* range */
                          "Some Text~~~~~~~~~~!",   /* text */
                          Jcpdf.topLeft, 20, 20,    /* position */
                          1.0,                      /* line spacing */
                          1,                        /* starting bates number */
                          0,                        /* bates padding */
                          "A",                      /* font */
                          20,                       /* font size */
                          0.5,                      /* r */
                          0.5,                      /* g */
                          0.5,                      /* b */
                          false,                    /* underneath */
                          "/CropBox",               /* relative to crop box */
                          true,                     /* outline text */
                          0.5,                      /* opacity */
                          Jcpdf.leftJustify,        /* justification */
                          false,                    /* midline */
                          false,                    /* topline */
                          0,                        /* rotation */
                          false,                    /* URL border */
                          "",                       /* filename */
                          1.0);                     /* line width */
            System.out.println("---cpdf_addText() rotated, Bates numbered");
            jcpdf.addText(false, textfile, "all", "Page %Bates", Jcpdf.left, 30.0, 0.0, 1.0, 7, 6,
                          "Helvetica", 14.0, 0.0, 0.0, 1.0, false, "/MediaBox", false, 1.0,
                          Jcpdf.centreJustify, true, false, 90, false, "", 1.0);
            System.out.println("---cpdf_addText() bad rotation");
            error(() -> jcpdf.addText(false, textfile, "all", "x", Jcpdf.left, 30.0, 0.0, 1.0, 0, 0,
                                      "Helvetica", 14.0, 0.0, 0.0, 0.0, false, "/MediaBox", false,
                                      1.0, Jcpdf.leftJustify, false, false, 45, false, "", 1.0),
                  true);
            System.out.println("---cpdf_addRectangle()");
            jcpdf.addRectangle(textfile, "all", 100.0, 50.0, Jcpdf.bottomLeft, 20.0, 0.0, 1.0, 0.0,
                               0.0, true, 2.0, 0.8, "/CropBox", false);
            System.out.println("---cpdf_addTextSimple()");
            jcpdf.addTextSimple(textfile, "all", "The text!", Jcpdf.topLeft, 20, 20,
                                Jcpdf.timesRoman, 50.0);
            jcpdf.toFile(textfile, "testoutputs/08added_text.pdf", false, false);
            System.out.println("---cpdf_removeText()");
            jcpdf.removeText(textfile, "all");
            jcpdf.toFile(textfile, "testoutputs/08removed_text.pdf", false, false);
        }
        System.out.println("---cpdf_textWidth()");
        p("width is %d thousandths of a point\n",
          jcpdf.textWidth(Jcpdf.timesRoman, "What is the width of this?"));
        try (Jcpdf.Pdf stamp = jcpdf.fromFile(logopdf, "");
             Jcpdf.Pdf stampee = jcpdf.fromFile(manual, ""))
        {
            System.out.println("---cpdf_stampOn()");
            jcpdf.stampOn(stamp, stampee, "all");
            System.out.println("---cpdf_stampUnder()");
            jcpdf.stampUnder(stamp, stampee, "all");
            System.out.println("---cpdf_stampExtended()");
            jcpdf.stampExtended(stamp, stampee, "all", true, true, Jcpdf.topLeft, 20, 20, "/CropBox");
            jcpdf.toFile(stamp, "testoutputs/08stamp_after.pdf", false, false);
            jcpdf.toFile(stampee, "testoutputs/08stampee_after.pdf", false, false);
        }
        try (Jcpdf.Pdf c1 = jcpdf.fromFile(logopdf, "");
             Jcpdf.Pdf c2 = jcpdf.fromFile(manual, ""))
        {
            System.out.println("---cpdf_combinePages()");
            try (Jcpdf.Pdf c3 = jcpdf.combinePages(c1, c2, false, false))
            {
                jcpdf.toFile(c3, "testoutputs/08c3after.pdf", false, false);
            }
            try (Jcpdf.Pdf c4 = jcpdf.combinePages(c2, c1, true, true))
            {
                jcpdf.toFile(c4, "testoutputs/08c4underneath.pdf", false, false);
            }
        }
        try (Jcpdf.Pdf undoc = jcpdf.fromFile(manual, "");
             Jcpdf.Pdf logo = jcpdf.fromFile(logopdf, ""))
        {
            System.out.println("---cpdf_stampAsXObject()");
            String name = jcpdf.stampAsXObject(undoc, "all", logo);
            String content = String.format("q 1 0 0 1 100 100 cm %s Do Q q 1 0 0 1 300 300 cm %s Do Q q 1 0 0 1 500 500 cm %s Do Q", name, name, name);
            System.out.println("---cpdf_addContent()");
            jcpdf.addContent(content, true, undoc, "all");
            jcpdf.toFile(undoc, "testoutputs/08demo.pdf", false, false);
        }
    }

    static void chapter9(Jcpdf jcpdf) throws Jcpdf.CpdfError
    {
        System.out.println("***** CHAPTER 9. Multipage facilities");
        try (Jcpdf.Pdf mp = jcpdf.fromFile(manual, "");
             Jcpdf.Pdf mp2 = jcpdf.fromFile(manual, "");
             Jcpdf.Pdf mp25 = jcpdf.fromFile(manual, "");
             Jcpdf.Pdf mp26 = jcpdf.fromFile(manual, "");
             Jcpdf.Pdf mp25a = jcpdf.fromFile(manual, "");
             Jcpdf.Pdf mp25b = jcpdf.fromFile(manual, "");
             Jcpdf.Pdf mp25c = jcpdf.fromFile(manual, "");
             Jcpdf.Pdf mp3 = jcpdf.fromFile(manual, "");
             Jcpdf.Pdf mp4 = jcpdf.fromFile(manual, "");
             Jcpdf.Pdf mp5 = jcpdf.fromFile(manual, "");
             Jcpdf.Pdf mp6 = jcpdf.fromFile(manual, "");
             Jcpdf.Pdf mp7 = jcpdf.fromFile(manual, ""))
        {
            System.out.println("---cpdf_twoUp()");
            jcpdf.twoUp(mp);
            jcpdf.toFile(mp, "testoutputs/09mp.pdf", false, false);
            System.out.println("---cpdf_twoUpStack()");
            jcpdf.twoUpStack(mp2);
            jcpdf.toFile(mp2, "testoutputs/09mp2.pdf", false, false);
            System.out.println("---cpdf_impose()");
            jcpdf.impose(mp25, 5.0, 4.0, false, false, false, false, false, 40.0, 20.0, 2.0);
            jcpdf.toFile(mp25, "testoutputs/09mp25.pdf", false, false);
            jcpdf.impose(mp26, 2000, 1000, true, false, false, false, false, 40.0, 20.0, 2.0);
            jcpdf.toFile(mp26, "testoutputs/09mp26.pdf", false, false);
            System.out.println("---cpdf_chop()");
            jcpdf.chop(mp25a, "all", 2, 3, false, false, false);
            jcpdf.toFile(mp25a, "testoutputs/09mp25a.pdf", false, false);
            System.out.println("---cpdf_chopH()");
            jcpdf.chopH(mp25b, "all", false, 200.);
            jcpdf.toFile(mp25b, "testoutputs/09mp25b.pdf", false, false);
            System.out.println("---cpdf_chopV()");
            jcpdf.chopV(mp25c, "all", true, 300.);
            jcpdf.toFile(mp25c, "testoutputs/09mp25c.pdf", false, false);
            System.out.println("---cpdf_padBefore()");
            jcpdf.padBefore(mp3, "1-10");
            jcpdf.toFile(mp3, "testoutputs/09mp3.pdf", false, false);
            System.out.println("---cpdf_padAfter()");
            jcpdf.padAfter(mp4, "1-10");
            jcpdf.toFile(mp4, "testoutputs/09mp4.pdf", false, false);
            System.out.println("---cpdf_padEvery()");
            jcpdf.padEvery(mp5, 5);
            jcpdf.toFile(mp5, "testoutputs/09mp5.pdf", false, false);
            System.out.println("---cpdf_padMultiple()");
            jcpdf.padMultiple(mp6, 10);
            jcpdf.toFile(mp6, "testoutputs/09mp6.pdf", false, false);
            System.out.println("---cpdf_padMultipleBefore()");
            jcpdf.padMultipleBefore(mp7, 23);
            jcpdf.toFile(mp7, "testoutputs/09mp7.pdf", false, false);
        }
    }

    static void chapter10(Jcpdf jcpdf) throws Jcpdf.CpdfError
    {
        System.out.println("***** CHAPTER 10. Annotations");
        try (Jcpdf.Pdf annot = jcpdf.fromFile(manual, ""))
        {
            System.out.println("---cpdf_annotationsJSON()");
            byte[] data = jcpdf.annotationsJSON(annot, "all", "", "");
            System.out.println("---cpdf_annotationsJSON() links only");
            jcpdf.addRedactionAnnotation(annot, "1", 10.0, 10.0, 50.0, 50.0, "", "Helvetica", 10.0);
            data = jcpdf.annotationsJSON(annot, "all", "", "");
            byte[] linkdata = jcpdf.annotationsJSON(annot, "all", "/Link", "");
            byte[] nonlinkdata = jcpdf.annotationsJSON(annot, "all", "", "/Link");
            p("all > links only > non-links > empty: %d\n",
              i(data.length > linkdata.length && linkdata.length > nonlinkdata.length && nonlinkdata.length > 10));
            p("Contains %d bytes of data\n", data.length);
            System.out.println("---cpdf_removeAnnotations()");
            jcpdf.removeAnnotations(annot, "1", "", "");
            System.out.println("---cpdf_setAnnotationsJSON()");
            jcpdf.setAnnotationsJSON(annot, data);
        }
    }

    static void chapter11(Jcpdf jcpdf) throws Jcpdf.CpdfError
    {
        System.out.println("***** CHAPTER 11. Document Information and Metadata");
        try (Jcpdf.Pdf info = jcpdf.fromFile(manual, "");
             Jcpdf.Pdf pijson = jcpdf.fromFile(manual, ""))
        {
            String r_info = "all";
            System.out.println("---cpdf_getVersion()");
            p("minor version:%d\n", jcpdf.getVersion(info));
            System.out.println("---cpdf_getMajorVersion()");
            p("major version:%d\n", jcpdf.getMajorVersion(info));
            System.out.println("---cpdf_getTitle()");
            p("title: %s\n", jcpdf.getTitle(info));
            System.out.println("---cpdf_getAuthor()");
            p("author: %s\n", jcpdf.getAuthor(info));
            System.out.println("---cpdf_getSubject()");
            p("subject: %s\n", jcpdf.getSubject(info));
            System.out.println("---cpdf_getKeywords()");
            p("keywords: %s\n", jcpdf.getKeywords(info));
            System.out.println("---cpdf_getCreator()");
            p("creator: %s\n", jcpdf.getCreator(info));
            System.out.println("---cpdf_getProducer()");
            p("producer: %s\n", jcpdf.getProducer(info));
            System.out.println("---cpdf_getCreationDate()");
            p("creationdate: %s\n", jcpdf.getCreationDate(info));
            System.out.println("---cpdf_getModificationDate()");
            p("modificationdate: %s\n", jcpdf.getModificationDate(info));
            System.out.println("---cpdf_getTitleXMP()");
            p("titleXMP: %s\n", jcpdf.getTitleXMP(info));
            System.out.println("---cpdf_getAuthorXMP()");
            p("authorXMP: %s\n", jcpdf.getAuthorXMP(info));
            System.out.println("---cpdf_getSubjectXMP()");
            p("subjectXMP: %s\n", jcpdf.getSubjectXMP(info));
            System.out.println("---cpdf_getKeywordsXMP()");
            p("keywordsXMP: %s\n", jcpdf.getKeywordsXMP(info));
            System.out.println("---cpdf_getCreatorXMP()");
            p("creatorXMP: %s\n", jcpdf.getCreatorXMP(info));
            System.out.println("---cpdf_getProducerXMP()");
            p("producerXMP: %s\n", jcpdf.getProducerXMP(info));
            System.out.println("---cpdf_getCreationDateXMP()");
            p("creationdateXMP: %s\n", jcpdf.getCreationDateXMP(info));
            System.out.println("---cpdf_getModificationDateXMP()");
            p("modificationdateXMP: %s\n", jcpdf.getModificationDateXMP(info));
            System.out.println("---cpdf_pageInfoJSON()");
            p("Contains %d bytes of data\n", jcpdf.pageInfoJSON(pijson).length);
            System.out.println("---cpdf_setTitle()");
            jcpdf.setTitle(info, "title");
            System.out.println("---cpdf_setAuthor()");
            jcpdf.setAuthor(info, "author");
            System.out.println("---cpdf_setSubject()");
            jcpdf.setSubject(info, "subject");
            System.out.println("---cpdf_setKeywords()");
            jcpdf.setKeywords(info, "keywords");
            System.out.println("---cpdf_setCreator()");
            jcpdf.setCreator(info, "creator");
            System.out.println("---cpdf_setProducer()");
            jcpdf.setProducer(info, "producer");
            System.out.println("---cpdf_setCreationDate()");
            jcpdf.setCreationDate(info, "now");
            System.out.println("---cpdf_setModificationDate()");
            jcpdf.setModificationDate(info, "now");
            System.out.println("---cpdf_setTitleXMP()");
            jcpdf.setTitleXMP(info, "title");
            System.out.println("---cpdf_setAuthorXMP()");
            jcpdf.setAuthorXMP(info, "author");
            System.out.println("---cpdf_setSubjectXMP()");
            jcpdf.setSubjectXMP(info, "subject");
            System.out.println("---cpdf_setKeywordsXMP()");
            jcpdf.setKeywordsXMP(info, "keywords");
            System.out.println("---cpdf_setCreatorXMP()");
            jcpdf.setCreatorXMP(info, "creator");
            System.out.println("---cpdf_setProducerXMP()");
            jcpdf.setProducerXMP(info, "producer");
            System.out.println("---cpdf_setCreationDateXMP()");
            jcpdf.setCreationDateXMP(info, "now");
            System.out.println("---cpdf_setModificationDateXMP()");
            jcpdf.setModificationDateXMP(info, "now");
            jcpdf.toFile(info, "testoutputs/11setinfo.pdf", false, false);
            System.out.println("---cpdf_getDateComponents()");
            int[] c = new int[8];
            jcpdf.getDateComponents("D:20061108125017Z", c);
            p("D:20061108125017Z = %d, %d, %d, %d, %d, %d, %d, %d\n",
              c[0], c[1], c[2], c[3], c[4], c[5], c[6], c[7]);
            System.out.println("---cpdf_dateStringOfComponents()");
            p("%s\n", jcpdf.dateStringOfComponents(c[0], c[1], c[2], c[3], c[4], c[5], c[6], c[7]));
            System.out.println("---cpdf_getPageRotation()");
            p("/Rotate on page 1 = %d\n", jcpdf.getPageRotation(info, 1));
            System.out.println("---cpdf_hasBox()");
            p("hasbox: %d\n", i(jcpdf.hasBox(info, 1, "/CropBox")));
            System.out.println("---cpdf_numAnnots()");
            p("numAnnots: %d\n", jcpdf.numAnnots(info, 1));
            double[] b = new double[4];
            System.out.println("---cpdf_getMediaBox()");
            jcpdf.getMediaBox(info, 1, b);
            p("Media: %f %f %f %f\n", b[0], b[1], b[2], b[3]);
            System.out.println("---cpdf_getCropBox()");
            jcpdf.getCropBox(info, 1, b);
            p("Crop: %f %f %f %f\n", b[0], b[1], b[2], b[3]);
            System.out.println("---cpdf_getBleedBox()");
            jcpdf.getBleedBox(info, 1, b);
            p("Bleed: %f %f %f %f\n", b[0], b[1], b[2], b[3]);
            System.out.println("---cpdf_getArtBox()");
            jcpdf.getArtBox(info, 1, b);
            p("Art: %f %f %f %f\n", b[0], b[1], b[2], b[3]);
            System.out.println("---cpdf_getTrimBox()");
            jcpdf.getTrimBox(info, 1, b);
            p("Trim: %f %f %f %f\n", b[0], b[1], b[2], b[3]);
            System.out.println("---cpdf_setMediaBox()");
            jcpdf.setMediabox(info, r_info, 100, 500, 150, 550);
            System.out.println("---cpdf_setCropBox()");
            jcpdf.setCropBox(info, r_info, 100, 500, 150, 550);
            System.out.println("---cpdf_setTrimBox()");
            jcpdf.setTrimBox(info, r_info, 100, 500, 150, 550);
            System.out.println("---cpdf_setArtBox()");
            jcpdf.setArtBox(info, r_info, 100, 500, 150, 550);
            System.out.println("---cpdf_setBleedBox()");
            jcpdf.setBleedBox(info, r_info, 100, 500, 150, 550);
            jcpdf.toFile(info, "testoutputs/11setboxes.pdf", false, false);
            System.out.println("---cpdf_markTrapped()");
            jcpdf.markTrapped(info);
            System.out.println("---cpdf_markTrappedXMP()");
            jcpdf.markTrappedXMP(info);
            jcpdf.toFile(info, "testoutputs/11trapped.pdf", false, false);
            System.out.println("---cpdf_markUntrapped()");
            jcpdf.markUntrapped(info);
            System.out.println("---cpdf_markUntrappedXMP()");
            jcpdf.markUntrappedXMP(info);
            jcpdf.toFile(info, "testoutputs/11untrapped.pdf", false, false);
            System.out.println("---cpdf_setPageLayout()");
            jcpdf.setPageLayout(info, Jcpdf.twoColumnLeft);
            System.out.println("---cpdf_getPageLayout()");
            jcpdf.getPageLayout(info);
            System.out.println("---cpdf_setPageMode()");
            jcpdf.setPageMode(info, Jcpdf.useOutlines);
            System.out.println("---cpdf_getPageMode()");
            jcpdf.getPageMode(info);
            System.out.println("---cpdf_hideToolbar()");
            jcpdf.hideToolbar(info, true);
            System.out.println("---cpdf_getHideToolbar()");
            jcpdf.getHideToolbar(info);
            System.out.println("---cpdf_hideMenubar()");
            jcpdf.hideMenubar(info, true);
            System.out.println("---cpdf_getHideMenubar()");
            jcpdf.getHideMenubar(info);
            System.out.println("---cpdf_hideWindowUi()");
            jcpdf.hideWindowUi(info, true);
            System.out.println("---cpdf_getHideWindowUi()");
            jcpdf.getHideWindowUi(info);
            System.out.println("---cpdf_fitWindow()");
            jcpdf.fitWindow(info, true);
            System.out.println("---cpdf_getFitWindow()");
            jcpdf.getFitWindow(info);
            System.out.println("---cpdf_centerWindow()");
            jcpdf.centerWindow(info, true);
            System.out.println("---cpdf_getCenterWindow()");
            jcpdf.getCenterWindow(info);
            System.out.println("---cpdf_displayDocTitle()");
            jcpdf.displayDocTitle(info, true);
            System.out.println("---cpdf_getDisplayDocTitle()");
            jcpdf.getDisplayDocTitle(info);
            System.out.println("---cpdf_nonFullScreenPageMode()");
            jcpdf.nonFullScreenPageMode(info, Jcpdf.useOutlines);
            System.out.println("---cpdf_getNonFullScreenPageMode()");
            jcpdf.getNonFullScreenPageMode(info);
            System.out.println("---cpdf_openAtPage()");
            jcpdf.openAtPage(info, true, 4);
            System.out.println("---cpdf_openAtPageCustom()");
            jcpdf.openAtPageCustom(info, "[4 /FitR 100 100 300 300]");
            jcpdf.toFile(info, "testoutputs/11open.pdf", false, false);
            System.out.println("---cpdf_setMetadataFromFile()");
            jcpdf.setMetadataFromFile(info, manual);
            jcpdf.toFile(info, "testoutputs/11metadata1.pdf", false, false);
            System.out.println("---cpdf_setMetadataFromByteArray()");
            jcpdf.setMetadataFromByteArray(info, "BYTEARRAY".getBytes(StandardCharsets.UTF_8));
            jcpdf.toFile(info, "testoutputs/11metadata2.pdf", false, false);
            System.out.println("---cpdf_getMetadata()");
            jcpdf.getMetadata(info);
            System.out.println("---cpdf_removeMetadata()");
            jcpdf.removeMetadata(info);
            System.out.println("---cpdf_createMetadata()");
            jcpdf.createMetadata(info);
            jcpdf.toFile(info, "testoutputs/11metadata3.pdf", false, false);
            System.out.println("---cpdf_setMetadataDate()");
            jcpdf.setMetadataDate(info, "now");
            jcpdf.toFile(info, "testoutputs/11metadata4.pdf", false, false);
            System.out.println("---cpdf_addPageLabels()");
            jcpdf.addPageLabels(info, Jcpdf.uppercaseRoman, "PREFIX-", 1, r_info, false);
            System.out.println("---cpdf_getPageLabels()");
            Jcpdf.PageLabel[] labels = jcpdf.getPageLabels(info);
            p("There are %d labels\n", labels.length);
            p("Page label: %d, %s, %d, %d\n", labels[0].style, labels[0].prefix,
              labels[0].startpage, labels[0].startvalue);
            System.out.println("---cpdf_removePageLabels()");
            jcpdf.removePageLabels(info);
            jcpdf.toFile(info, "testoutputs/11pagelabels.pdf", false, false);
            System.out.println("---cpdf_getPageLabelStringForPage()");
            p("Label string is %s\n", jcpdf.getPageLabelStringForPage(info, 1));
        }
        System.out.println("---cpdf_compositionJSON()");
        try (Jcpdf.Pdf compjson = jcpdf.fromFile(manual, ""))
        {
            p("Contains %d bytes of data\n", jcpdf.compositionJSON(1000000, compjson).length);
        }
    }

    static void chapter12(Jcpdf jcpdf) throws Jcpdf.CpdfError
    {
        System.out.println("***** CHAPTER 12. File Attachments");
        try (Jcpdf.Pdf attachments = jcpdf.fromFile("testinputs/has_attachments.pdf", ""))
        {
            System.out.println("---cpdf_attachFile()");
            jcpdf.attachFile("testinputs/image.pdf", attachments);
            System.out.println("---cpdf_attachFileToPage()");
            jcpdf.attachFileToPage("testinputs/image.pdf", attachments, 1);
            System.out.println("---cpdf_attachFileFromMemory()");
            jcpdf.attachFileFromMemory(new byte[0], "metadata.txt", attachments);
            System.out.println("---cpdf_attachFileToPageFromMemory()");
            jcpdf.attachFileToPageFromMemory(new byte[0], "metadata.txt", attachments, 1);
            jcpdf.toFile(attachments, "testoutputs/12with_attachments.pdf", false, false);
            System.out.println("---cpdf_getAttachments()");
            Jcpdf.Attachment[] atts = jcpdf.getAttachments(attachments);
            p("There are %d attachments to get\n", atts.length);
            for (int x = 0; x < atts.length; x++)
            {
                p("Attachment %d is named %s\n", x, atts[x].name);
                p("It is on page %d\n", atts[x].page);
                p("Contains %d bytes of data\n", atts[x].data.length);
            }
            System.out.println("---cpdf_attachmentsJSON()");
            byte[] attjson = jcpdf.attachmentsJSON(attachments, true);
            p("Contains %d bytes of data\n", attjson.length);
            byte[] attjson_nodata = jcpdf.attachmentsJSON(attachments, false);
            p("Without data: %s\n", str(attjson_nodata));
            System.out.println("---cpdf_removeAttachedFiles()");
            jcpdf.removeAttachedFiles(attachments);
            jcpdf.toFile(attachments, "testoutputs/12removed_attachments.pdf", false, false);
            System.out.println("---cpdf_addAttachmentsJSON()");
            jcpdf.addAttachmentsJSON(attachments, attjson);
            Jcpdf.Attachment[] readded = jcpdf.getAttachments(attachments);
            p("There are %d attachments after adding from JSON\n", readded.length);
            for (Jcpdf.Attachment a : readded)
                p("%s on page %d, %d bytes\n", a.name, a.page, a.data.length);
            jcpdf.toFile(attachments, "testoutputs/12attachmentsjson.pdf", false, false);
            System.out.println("---cpdf_addAttachmentsJSON() with bad JSON");
            error(() -> jcpdf.addAttachmentsJSON(attachments, "[{\"Page\": 0}]".getBytes(StandardCharsets.UTF_8)), false);
        }
    }

    static void chapter13(Jcpdf jcpdf) throws Jcpdf.CpdfError
    {
        System.out.println("***** CHAPTER 13. Images");
        System.out.println("---cpdf_getImages()");
        try (Jcpdf.Pdf images2 = jcpdf.fromFile("testinputs/image.pdf", "");
             Jcpdf.Pdf images = jcpdf.fromFile("testinputs/image.pdf", ""))
        {
            for (Jcpdf.Image m : jcpdf.getImages(images2, true))
                p("IMAGE: %d, %s, %s, %d, %d, %d, %d, %s, %s\n", m.objnum, m.pages, m.name,
                  m.width, m.height, m.size, m.bpc, m.colspace, m.filter);
            System.out.println("---cpdf_getImageResolution()");
            for (Jcpdf.ImageResolution r : jcpdf.getImageResolution(images, 500000., true))
                p("IMAGE: %d, %s, %d, %d, %f, %f, %d\n", r.page, r.name, r.xpixels, r.ypixels,
                  r.xres, r.yres, r.objnum);
            System.out.println("---cpdf_imageResolutionJSON()");
            p("Contains %d bytes of data\n", jcpdf.imageResolutionJSON(images, 300., true).length);
            System.out.println("---cpdf_imagesJSON()");
            p("Contains %d bytes of data\n", jcpdf.imagesJSON(images, true).length);
        }
    }

    static void chapter14(Jcpdf jcpdf) throws Jcpdf.CpdfError
    {
        System.out.println("***** CHAPTER 14. Fonts");
        try (Jcpdf.Pdf fonts = jcpdf.fromFile(manual, "");
             Jcpdf.Pdf fonts2 = jcpdf.fromFile("testinputs/frontmatter.pdf", "");
             Jcpdf.Pdf fontsjson = jcpdf.fromFile(manual, ""))
        {
            System.out.println("---cpdf_getFonts()");
            Jcpdf.Font[] fontlist = jcpdf.getFonts(fonts);
            for (int x = 0; x < 1; x++)
                p("Page %d, font %s has type %s and encoding %s\n", fontlist[x].page,
                  fontlist[x].name, fontlist[x].type, fontlist[x].encoding);
            System.out.println("---cpdf_fontsJSON()");
            p("Contains %d bytes of data\n", jcpdf.fontsJSON(fontsjson).length);
            System.out.println("---cpdf_copyFont()");
            jcpdf.copyFont(fonts, fonts2, "all", 1, "/F55");
            jcpdf.toFile(fonts2, "testoutputs/14copy_font.pdf", false, false);
            for (Jcpdf.Font f : jcpdf.getFonts(fonts2))
                if (f.page == 1) p("After copy, page 1 has font %s\n", f.name);
            System.out.println("---cpdf_copyFont() with a missing font");
            error(() -> jcpdf.copyFont(fonts, fonts2, "all", 1, "/NoSuchFont"), false);
            System.out.println("---cpdf_getMissingFonts()");
            try (Jcpdf.Pdf hello = jcpdf.fromFile(hellopdf, ""))
            {
                Jcpdf.MissingFont[] missing = jcpdf.getMissingFonts(hello, "all");
                p("There are %d missing fonts\n", missing.length);
                for (Jcpdf.MissingFont m : missing)
                    p("Page %d, font %s, type %s, basefont %s, encoding %s\n", m.page, m.name,
                      m.type, m.basefont, m.encoding);
            }
            System.out.println("---cpdf_embedMissingFonts()");
            jcpdf.setToolPath("gs", "/no/such/gs");
            error(() -> jcpdf.embedMissingFonts(hellopdf, "testoutputs/14embedded.pdf"), true);
            jcpdf.setToolPath("gs", "gs");
            System.out.println("---cpdf_extractFontFile()");
            p("Font file has %d bytes\n", jcpdf.extractFontFile(fonts, 1, "/F55").length);
            System.out.println("---cpdf_extractFontFile() by base font name");
            p("Font file has %d bytes\n", jcpdf.extractFontFile(fonts, 1, "/MBTGWJ+NimbusSanL-Bold").length);
            System.out.println("---cpdf_extractFontFile() with a missing font");
            error(() -> jcpdf.extractFontFile(fonts, 1, "/NoSuchFont"), true);
            System.out.println("---cpdf_getFontTable()");
            Jcpdf.FontTableEntry[] table = jcpdf.getFontTable(fonts, 1, "/F55");
            p("Font table has %d entries\n", table.length);
            for (int x = 0; x < table.length && x < 3; x++)
                p("%d = U+%s (%s - %s) = %s\n", table[x].code, table[x].unicode, table[x].utf8,
                  table[x].unicodename, table[x].glyphname);
            System.out.println("---cpdf_getFontTable() by base font name");
            table = jcpdf.getFontTable(fonts, 1, "/MBTGWJ+NimbusSanL-Bold");
            p("Font table has %d entries\n", table.length);
            System.out.println("---cpdf_removeFonts()");
            jcpdf.removeFonts(fonts);
            jcpdf.toFile(fonts, "testoutputs/14remove_fonts.pdf", false, false);
        }
    }

    static void chapter15(Jcpdf jcpdf) throws Jcpdf.CpdfError
    {
        System.out.println("***** CHAPTER 15. PDF and JSON");
        System.out.println("---cpdf_outputJSON()");
    }

    static void chapter16(Jcpdf jcpdf) throws Jcpdf.CpdfError
    {
        try (Jcpdf.Pdf ocg = jcpdf.fromFile("testinputs/has_ocgs.pdf", ""))
        {
            System.out.println("***** CHAPTER 16. Optional Content Groups");
            System.out.println("---cpdf_getOCGList()");
            System.out.println(jcpdf.getOCGList(ocg)[0]);
            System.out.println("---cpdf_OCGCoalesce()");
            jcpdf.OCGCoalesce(ocg);
            System.out.println("---cpdf_OCGRename()");
            jcpdf.OCGRename(ocg, "Layer 1", "Layer 2");
            System.out.println("---cpdf_OCGOrderAll()");
            jcpdf.OCGOrderAll(ocg);
        }
    }

    static void chapter17(Jcpdf jcpdf) throws Jcpdf.CpdfError
    {
        System.out.println("***** CHAPTER 17. Creating New PDFs");
        System.out.println("---cpdf_blankDocument()");
        try (Jcpdf.Pdf blankdoc = jcpdf.blankDocument(100.0, 200.0, 20))
        {
            jcpdf.toFile(blankdoc, "testoutputs/17blank.pdf", false, false);
        }
        System.out.println("---cpdf_blankDocumentPaper()");
        try (Jcpdf.Pdf blanksized = jcpdf.blankDocumentPaper(Jcpdf.a4portrait, 10))
        {
            jcpdf.toFile(blanksized, "testoutputs/17blanka4.pdf", false, false);
        }
        System.out.println("---cpdf_textToPDF()");
        try (Jcpdf.Pdf ttpdf = jcpdf.textToPDF(500.0, 600.0, "A", 8.0, 0.0, 0.0, 0.5, 72.0, "Testjcpdf.java"))
        {
            jcpdf.toFile(ttpdf, "testoutputs/17ttpdf.pdf", false, false);
        }
        System.out.println("---cpdf_textToPDFMemory()");
        byte[] s = "Hello, World!".getBytes(StandardCharsets.UTF_8);
        try (Jcpdf.Pdf ttpdf2 = jcpdf.textToPDFMemory(500.0, 600.0, "A", 8.0, 0.0, 0.0, 0.0, -1.0, s))
        {
            jcpdf.toFile(ttpdf2, "testoutputs/17ttpdf2.pdf", false, false);
        }
        System.out.println("---cpdf_textToPDFPaper()");
        try (Jcpdf.Pdf ttpdfpaper = jcpdf.textToPDFPaper(Jcpdf.a4portrait, "A", 10.0, 0.0, 0.0, 0.0, -1.0, "Testjcpdf.java"))
        {
            jcpdf.toFile(ttpdfpaper, "testoutputs/17ttpdfpaper.pdf", false, false);
        }
        System.out.println("---cpdf_textToPDFPaperMemory()");
        try (Jcpdf.Pdf ttpdfpaper2 = jcpdf.textToPDFPaperMemory(Jcpdf.a4portrait, "A", 10.0, 1.0, 0.0, 0.0, 36.0, s))
        {
            jcpdf.toFile(ttpdfpaper2, "testoutputs/17ttpdfpaper2.pdf", false, false);
        }
        System.out.println("---cpdf_fromPNG()");
        try (Jcpdf.Pdf png = jcpdf.fromPNG("testinputs/png.png"))
        {
            jcpdf.toFile(png, "testoutputs/17png.pdf", false, false);
        }
        System.out.println("---cpdf_fromPNGMemory()");
        try (Jcpdf.Pdf png2 = jcpdf.fromPNGMemory(readFile("testinputs/png.png")))
        {
            jcpdf.toFile(png2, "testoutputs/17png2.pdf", false, false);
        }
        System.out.println("---cpdf_fromJPEG()");
        try (Jcpdf.Pdf jpg = jcpdf.fromJPEG("testinputs/jpg.jpg"))
        {
            jcpdf.toFile(jpg, "testoutputs/17jpg.pdf", false, false);
        }
        System.out.println("---cpdf_fromJPEGMemory()");
        try (Jcpdf.Pdf jpg2 = jcpdf.fromJPEGMemory(readFile("testinputs/jpg.jpg")))
        {
            jcpdf.toFile(jpg2, "testoutputs/17jpg2.pdf", false, false);
        }
    }

    static void chapter18(Jcpdf jcpdf) throws Jcpdf.CpdfError
    {
        System.out.println("***** CHAPTER 18. Drawing on PDFs");
        try (Jcpdf.Pdf draw = jcpdf.fromFile(hellopdf, ""))
        {
            System.out.println("---cpdf_drawBegin()");
            jcpdf.drawBegin();
            System.out.println("---cpdf_drawTo()");
            jcpdf.drawTo(0, 0);
            System.out.println("---cpdf_drawLine()");
            jcpdf.drawLine(100, 100);
            System.out.println("---cpdf_drawStroke()");
            jcpdf.drawStroke();
            System.out.println("---cpdf_drawRect()");
            jcpdf.drawRect(200.0, 200.0, 300.0, 300.0);
            jcpdf.drawFill();
            System.out.println("---cpdf_drawBez()");
            jcpdf.drawTo(300.0, 300.0);
            jcpdf.drawStrokeColRGB(1.0, 0.0, 0.0);
            jcpdf.drawBez(100.0, 200.0, 100.0, 100.0, 200.0, 250.0);
            System.out.println("---cpdf_drawBez23()");
            jcpdf.drawBez23(50.0, 450.0, 200.0, 50.0);
            System.out.println("---cpdf_drawBez13()");
            jcpdf.drawBez13(75.0, 150.0, 123.0, 456.0);
            jcpdf.drawStroke();
            System.out.println("---cpdf_drawCircle()");
            jcpdf.drawFillColRGB(0.0, 1.0, 0.5);
            jcpdf.drawCircle(500.0, 400.0, 50.0);
            jcpdf.drawFill();
            System.out.println("---cpdf_drawStrokeColGrey()");
            jcpdf.drawStrokeColGrey(0.5);
            jcpdf.drawCircle(500.0, 420.0, 50.0);
            jcpdf.drawStroke();
            System.out.println("---cpdf_drawStrokeColRGB()");
            jcpdf.drawStrokeColRGB(0.5, 0.0, 0.5);
            jcpdf.drawCircle(500.0, 440.0, 50.0);
            jcpdf.drawStroke();
            System.out.println("---cpdf_drawStrokeColCYMK()");
            jcpdf.drawStrokeColCYMK(0.3, 0.4, 0.5, 0.1);
            jcpdf.drawCircle(500.0, 460.0, 50.0);
            jcpdf.drawStroke();
            System.out.println("---cpdf_drawFillColGrey()");
            jcpdf.drawFillColGrey(0.5);
            jcpdf.drawCircle(500.0, 480.0, 50.0);
            jcpdf.drawFill();
            System.out.println("---cpdf_drawFillColRGB()");
            jcpdf.drawFillColRGB(0.5, 0.0, 0.5);
            jcpdf.drawCircle(500.0, 500.0, 50.0);
            jcpdf.drawFill();
            System.out.println("---cpdf_drawFillColCYMK()");
            jcpdf.drawFillColCYMK(0.3, 0.4, 0.5, 0.1);
            jcpdf.drawCircle(500.0, 520.0, 50.0);
            jcpdf.drawFill();
            System.out.println("---cpdf_drawFill()");
            jcpdf.drawFill();
            jcpdf.drawTo(100, 100);
            jcpdf.drawLine(100, 300);
            jcpdf.drawLine(200, 100);
            jcpdf.drawLine(0, 200);
            jcpdf.drawLine(200, 200);
            jcpdf.drawClose();
            System.out.println("---cpdf_drawFillEo()");
            jcpdf.drawFill();
            jcpdf.drawFillColRGB(0, 0.5, 0);
            jcpdf.drawTo(100, 100);
            jcpdf.drawLine(100, 300);
            jcpdf.drawLine(200, 100);
            jcpdf.drawLine(0, 200);
            jcpdf.drawLine(200, 200);
            jcpdf.drawClose();
            System.out.println("---cpdf_drawFillEo()");
            jcpdf.drawFillEo();
            jcpdf.drawTo(300, 300);
            jcpdf.drawLine(300, 500);
            jcpdf.drawLine(400, 300);
            jcpdf.drawLine(200, 400);
            jcpdf.drawLine(400, 400);
            jcpdf.drawClose();
            System.out.println("---cpdf_drawStrokeFill()");
            jcpdf.drawStrokeFill();
            jcpdf.drawFillColRGB(0, 0, 0.5);
            jcpdf.drawStrokeColRGB(0, 0.5, 0.5);
            jcpdf.drawFillEo();
            jcpdf.drawTo(300, 300);
            jcpdf.drawLine(300, 500);
            jcpdf.drawLine(400, 300);
            jcpdf.drawLine(200, 400);
            jcpdf.drawLine(400, 400);
            jcpdf.drawClose();
            System.out.println("---cpdf_drawStrokeFillEo()");
            jcpdf.drawStrokeFillEo();
            System.out.println("---cpdf_drawClose()");
            jcpdf.drawClose();
            jcpdf.drawPush();
            jcpdf.drawCircle(300, 300, 100);
            System.out.println("---cpdf_drawClip()");
            jcpdf.drawClip();
            jcpdf.drawCircle(300, 350, 100);
            jcpdf.drawFill();
            jcpdf.drawCircle(500, 500, 300);
            System.out.println("---cpdf_drawClipEo()");
            jcpdf.drawClipEo();
            jcpdf.drawCircle(500, 550, 300);
            jcpdf.drawFill();
            jcpdf.drawPop();
            System.out.println("---cpdf_drawThick()");
            jcpdf.drawThick(20.0);
            jcpdf.drawTo(0, 0);
            jcpdf.drawLine(100, 50);
            jcpdf.drawStroke();
            System.out.println("---cpdf_drawCap()");
            jcpdf.drawCap(Jcpdf.capRound);
            jcpdf.drawTo(100, 100);
            jcpdf.drawLine(150, 100);
            jcpdf.drawStroke();
            System.out.println("---cpdf_drawJoin()");
            jcpdf.drawJoin(Jcpdf.joinRound);
            jcpdf.drawTo(200, 200);
            jcpdf.drawLine(250, 200);
            jcpdf.drawLine(350, 0);
            jcpdf.drawStroke();
            System.out.println("---cpdf_drawMiter()");
            jcpdf.drawMiter(0.0);
            System.out.println("---cpdf_drawDash()");
            jcpdf.drawDash("30 20 10");
            jcpdf.drawStrokeColRGB(0, 0.0, 0.9);
            jcpdf.drawTo(200, 200);
            jcpdf.drawLine(250, 200);
            jcpdf.drawLine(350, 0);
            jcpdf.drawStroke();
            /* Here, we will use push/pop and the translation functions to draw
             * a rectangle, transformed */
            jcpdf.drawThick(5);
            jcpdf.drawRect(100, 500, 100, 100);
            jcpdf.drawStroke();
            System.out.println("---cpdf_drawPush()");
            jcpdf.drawPush();
            System.out.println("---cpdf_drawPop()");
            jcpdf.drawPop();
            System.out.println("---cpdf_drawMTrans()");
            jcpdf.drawPush();
            jcpdf.drawMTrans(20.0, 20.0);
            jcpdf.drawRect(100, 500, 100, 100);
            jcpdf.drawStroke();
            jcpdf.drawPop();
            System.out.println("---cpdf_drawMRot()");
            jcpdf.drawPush();
            jcpdf.drawMRot(0.0, 0.0, 0.1);
            jcpdf.drawRect(100, 500, 100, 100);
            jcpdf.drawStroke();
            jcpdf.drawPop();
            System.out.println("---cpdf_drawMScale()");
            jcpdf.drawPush();
            jcpdf.drawMScale(0.0, 0.0, 0.9, 1.1);
            jcpdf.drawRect(100, 500, 100, 100);
            jcpdf.drawStroke();
            jcpdf.drawPop();
            System.out.println("---cpdf_drawShearX()");
            jcpdf.drawPush();
            jcpdf.drawMShearX(100.0, 500.0, 0.5);
            jcpdf.drawRect(100, 500, 100, 100);
            jcpdf.drawStroke();
            jcpdf.drawPop();
            System.out.println("---cpdf_drawShearY()");
            jcpdf.drawPush();
            jcpdf.drawMShearY(100.0, 500.0, 0.5);
            jcpdf.drawRect(100, 500, 100, 100);
            jcpdf.drawStroke();
            jcpdf.drawPop();
            System.out.println("---cpdf_drawMatrix()");
            jcpdf.drawPush();
            jcpdf.drawMatrix(0.0, 1.0, 2.0, 3.0, 4.0, 5.0);
            jcpdf.drawRect(100, 500, 100, 100);
            jcpdf.drawStroke();
            jcpdf.drawPop();
            System.out.println("---cpdf_drawXObjBBox()");
            jcpdf.drawXObjBBox(0.0, 0.0, 1000.0, 1000.0);
            System.out.println("---cpdf_drawXObj()");
            jcpdf.drawXObj("A");
            jcpdf.drawCircle(0.0, 0.0, 200.0);
            jcpdf.drawStroke();
            System.out.println("---cpdf_drawEndXObj()");
            jcpdf.drawEndXObj();
            System.out.println("---cpdf_drawUse()");
            jcpdf.drawUse("A");
            jcpdf.drawMTrans(100, 100);
            jcpdf.drawUse("A");
            jcpdf.drawPush();
            jcpdf.drawMScale(0, 0, 100, 100);
            System.out.println("---cpdf_drawJPEG()");
            jcpdf.drawJPEG("A", "testinputs/jpg.jpg");
            System.out.println("---cpdf_drawJPEGMemory()");
            jcpdf.drawJPEGMemory("A2", readFile("testinputs/jpg.jpg"));
            System.out.println("---cpdf_drawPNG()");
            jcpdf.drawPNG("B", "testinputs/png.png");
            System.out.println("---cpdf_drawPNGMemory()");
            jcpdf.drawPNGMemory("B2", readFile("testinputs/png.png"));
            System.out.println("---cpdf_drawImage()");
            jcpdf.drawImage("A");
            jcpdf.drawMScale(0, 0, 0.95, 0.95);
            jcpdf.drawImage("B");
            jcpdf.drawMScale(0, 0, 0.95, 0.95);
            jcpdf.drawImage("A2");
            jcpdf.drawMScale(0, 0, 0.95, 0.95);
            jcpdf.drawImage("B2");
            jcpdf.drawPop();
            System.out.println("---cpdf_drawFillOpacity()");
            jcpdf.drawFillOpacity(0.5);
            System.out.println("---cpdf_drawStrokeOpacity()");
            jcpdf.drawStrokeOpacity(0.5);
            jcpdf.drawCircle(0., 0., 300.);
            jcpdf.drawStrokeFill();
            System.out.println("---cpdf_drawBT()");
            jcpdf.drawBT();
            System.out.println("---cpdf_loadFont()");
            jcpdf.loadFont("A", "testinputs/NotoSans-Black.ttf");
            System.out.println("---cpdf_drawFont()");
            jcpdf.drawFont("Times-Roman");
            System.out.println("---cpdf_drawFontSize()");
            jcpdf.drawFontSize(15.0);
            System.out.println("---cpdf_drawText()");
            jcpdf.drawText("Hello!");
            jcpdf.drawFont("A");
            System.out.println("---cpdf_drawSText()");
            jcpdf.drawSText("Page %Page with bates |%Bates|");
            System.out.println("---cpdf_drawET()");
            jcpdf.drawET();
            jcpdf.drawMTrans(100, 100);
            jcpdf.drawDash("0");
            jcpdf.drawStrokeColGrey(1.0);
            jcpdf.drawThick(0.5);
            System.out.println("---cpdf_drawCharSpace()");
            jcpdf.drawCharSpace(10.0);
            System.out.println("---cpdf_drawWordSpace()");
            jcpdf.drawWordSpace(20.0);
            System.out.println("---cpdf_drawTextScale()");
            jcpdf.drawTextScale(70.0);
            System.out.println("---cpdf_drawRenderMode()");
            jcpdf.drawRenderMode(1);
            System.out.println("---cpdf_drawRise()");
            jcpdf.drawRise(10.0);
            jcpdf.drawBT();
            jcpdf.drawText("With parameters...");
            System.out.println("---cpdf_drawLeading()");
            jcpdf.drawLeading(30.0);
            System.out.println("---cpdf_drawNL()");
            jcpdf.drawNL();
            jcpdf.drawText("another line...");
            jcpdf.drawNL();
            jcpdf.drawText("and yet more......");
            jcpdf.drawET();
            System.out.println("---cpdf_drawNewPage()");
            jcpdf.drawNewPage();
            jcpdf.drawBT();
            jcpdf.drawText("Another page");
            jcpdf.drawET();
            System.out.println("---cpdf_drawEndExtended()");
            jcpdf.drawEndExtended(draw, "all", true, 10, "filename.txt");
            jcpdf.toFile(draw, "testoutputs/drawn.pdf", false, false);
        }
    }

    static void chapter19(Jcpdf jcpdf) throws Jcpdf.CpdfError
    {
        System.out.println("***** CHAPTER 19. Miscellaneous");
        Jcpdf.Pdf[] m = new Jcpdf.Pdf[17];
        for (int x = 1; x <= 12; x++) m[x] = jcpdf.fromFile(manual, "");
        String misc_r = "all";
        try (Jcpdf.Pdf misclogo = jcpdf.fromFile(logopdf, ""))
        {
            System.out.println("---cpdf_draft()");
            jcpdf.draft(m[1], misc_r, true);
            jcpdf.toFile(m[1], "testoutputs/99draft.pdf", false, false);
            System.out.println("---cpdf_removeAllText()");
            jcpdf.removeAllText(m[2], misc_r);
            jcpdf.toFile(m[2], "testoutputs/99removealltext.pdf", false, false);
            System.out.println("---cpdf_blackText()");
            jcpdf.blackText(m[3], misc_r);
            jcpdf.toFile(m[3], "testoutputs/99blacktext.pdf", false, false);
            System.out.println("---cpdf_blackLines()");
            jcpdf.blackLines(m[4], misc_r);
            jcpdf.toFile(m[4], "testoutputs/99blacklines.pdf", false, false);
            System.out.println("---cpdf_blackFills()");
            jcpdf.blackFills(m[5], misc_r);
            System.out.println("---cpdf_revealText()");
            try (Jcpdf.Pdf reveal = jcpdf.fromFile(manual, ""))
            {
                jcpdf.revealText(reveal, misc_r);
                jcpdf.toFile(reveal, "testoutputs/99revealtext.pdf", false, false);
            }
            System.out.println("---cpdf_getSpotColours()");
            try (Jcpdf.Pdf spot = jcpdf.fromFile("testinputs/spot.pdf", ""))
            {
                String[] spots = jcpdf.getSpotColours(spot);
                p("There are %d spot colours\n", spots.length);
                for (String s : spots) p("Spot colour %s\n", s);
            }
            jcpdf.toFile(m[5], "testoutputs/99blackfills.pdf", false, false);
            System.out.println("---cpdf_thinLines()");
            jcpdf.thinLines(m[6], misc_r, 2.0);
            jcpdf.toFile(m[6], "testoutputs/99thinlines.pdf", false, false);
            System.out.println("---cpdf_copyId()");
            jcpdf.copyId(misclogo, m[7]);
            jcpdf.toFile(m[7], "testoutputs/99copyid.pdf", false, false);
            System.out.println("---cpdf_removeId()");
            jcpdf.removeId(m[8]);
            jcpdf.toFile(m[8], "testoutputs/99removeid.pdf", false, false);
            System.out.println("---cpdf_setVersion()");
            jcpdf.setVersion(m[9], 1);
            jcpdf.toFile(m[9], "testoutputs/99setversion.pdf", false, false);
            System.out.println("---cpdf_setFullVersion()");
            jcpdf.setFullVersion(m[10], 2, 0);
            jcpdf.toFile(m[10], "testoutputs/99setfullversion.pdf", false, false);
            System.out.println("---cpdf_removeDictEntry()");
            for (int x = 13; x <= 16; x++) m[x] = jcpdf.fromFile(manual, "");
            jcpdf.removeDictEntry(m[11], "/Producer");
            jcpdf.toFile(m[11], "testoutputs/99removedictentry.pdf", false, false);
            System.out.println("---cpdf_removeDictEntrySearch()");
            jcpdf.removeDictEntrySearch(m[13], "/Producer", "1");
            jcpdf.toFile(m[13], "testoutputs/99removedictentrysearch.pdf", false, false);
            System.out.println("---cpdf_replaceDictEntry()");
            jcpdf.replaceDictEntry(m[14], "/Producer", "\"NewProducer\"");
            jcpdf.toFile(m[14], "testoutputs/99replacedictentry.pdf", false, false);
            System.out.println("---cpdf_replaceDictEntrySearch()");
            jcpdf.replaceDictEntrySearch(m[15], "/Producer", "\"NewProducer2\"", "\"pdfTeX-1.40.22\"");
            jcpdf.toFile(m[15], "testoutputs/99replacedictentrysearch.pdf", false, false);
            System.out.println("---cpdf_getDictEntries()");
            p("length of entries data = %d\n", jcpdf.getDictEntries(m[16], "/Producer").length);
            System.out.println("---cpdf_removeClipping()");
            jcpdf.removeClipping(m[12], misc_r);
            jcpdf.toFile(m[12], "testoutputs/99removeclipping.pdf", false, false);
        }
        for (int x = 1; x <= 16; x++) m[x].close();
    }

    /* Functions added for cpdf 2.8 - 2.9.3, by chapter */
    static void newFunctions(Jcpdf jcpdf) throws Jcpdf.CpdfError
    {
        System.out.println("***** NEW FUNCTIONS (cpdf 2.8 - 2.9.3)");

        /* CHAPTER 1. Basics */
        System.out.println("---cpdf_numberRevisions()");
        p("revisions = %d\n", jcpdf.numberRevisions(manual));
        System.out.println("---cpdf_fromFileRevision()");
        try (Jcpdf.Pdf rev = jcpdf.fromFileRevision(manual, "", 1))
        {
            p("pages = %d\n", jcpdf.pages(rev));
        }
        System.out.println("---cpdf_setToolPath()");
        jcpdf.setToolPath("gs", "gs");
        jcpdf.setToolPath("magick", "magick");
        error(() -> jcpdf.setToolPath("nosuchtool", "x"), true);

        System.out.println("---cpdf_toMemoryExt()");
        int[] perms = new int[] {Jcpdf.noEdit, Jcpdf.noCopy};
        try (Jcpdf.Pdf n1 = jcpdf.fromFile(manual, ""))
        {
            byte[] mem = jcpdf.toMemoryExt(n1, false, false, true, true, true);
            System.out.println("---cpdf_pagesFastMemory()");
            p("pages = %d\n", jcpdf.pagesFastMemory("", mem));
        }
        System.out.println("---cpdf_toMemoryEncrypted()");
        try (Jcpdf.Pdf n1 = jcpdf.fromFile(manual, ""))
        {
            byte[] mem = jcpdf.toMemoryEncrypted(n1, Jcpdf.aes256bitisotrue, perms, "owner", "user", false, false);
            try (Jcpdf.Pdf fromenc = jcpdf.fromMemory(mem, "user"))
            {
                p("encrypted in memory, read back with user password: %d pages\n",
                  jcpdf.pagesFastMemory("user", mem));
            }
        }
        System.out.println("---cpdf_toMemoryEncryptedExt()");
        try (Jcpdf.Pdf n1b = jcpdf.fromFile(manual, ""))
        {
            byte[] mem = jcpdf.toMemoryEncryptedExt(n1b, Jcpdf.aes128bittrue, perms, "owner", "", false, false, true, true, true);
            p("encrypted length > 0: %d\n", i(mem.length > 0));
        }

        /* CHAPTER 0. Preliminaries */
        System.out.println("---cpdf_setProcessStructTrees()");
        jcpdf.setProcessStructTrees(true);
        try (Jcpdf.Pdf uastamp = jcpdf.blankDocumentPDFUA(Jcpdf.PDFUA2, "Stamped PDF/UA-2", Jcpdf.a4portrait, 1))
        {
            jcpdf.addTextSimple(uastamp, "all", "Added with struct tree processing", Jcpdf.top, 50.0, 0.0, "Helvetica", 20.0);
            jcpdf.toFile(uastamp, "testoutputs/00processstructtrees.pdf", false, false);
        }
        jcpdf.setProcessStructTrees(false);

        /* CHAPTER 6. Bookmarks */
        System.out.println("---cpdf_getBookmarksJSON() preserving actions");
        try (Jcpdf.Pdf n6 = jcpdf.fromFile(manual, ""))
        {
            byte[] n6data = jcpdf.getBookmarksJSON(n6, true);
            jcpdf.setBookmarksJSON(n6, n6data);
            jcpdf.toFile(n6, "testoutputs/06bookmarksjsonactions.pdf", false, false);
        }

        /* CHAPTER 3. Pages */
        try (Jcpdf.Pdf n3 = jcpdf.fromFile(manual, ""))
        {
            System.out.println("---cpdf_centerToFit()");
            jcpdf.centerToFit(n3, "all", 800.0, 900.0);
            jcpdf.toFile(n3, "testoutputs/03centertofit.pdf", false, false);
            System.out.println("---cpdf_centerToFitPaper()");
            jcpdf.centerToFitPaper(n3, "all", Jcpdf.a3portrait);
            jcpdf.toFile(n3, "testoutputs/03centertofitpaper.pdf", false, false);
            System.out.println("---cpdf_stretch()");
            jcpdf.stretch(n3, "all", 300.0, 600.0);
            jcpdf.toFile(n3, "testoutputs/03stretch.pdf", false, false);
        }

        /* CHAPTER 7. Presentations */
        System.out.println("---cpdf_presentation()");
        try (Jcpdf.Pdf n7 = jcpdf.fromFile(manual, ""))
        {
            jcpdf.presentation(n7, "1-5", "Split", 10.0, true, true, 0, 1.0);
            jcpdf.toFile(n7, "testoutputs/07presentation.pdf", false, false);
        }

        /* CHAPTER 10. Annotations */
        try (Jcpdf.Pdf n10 = jcpdf.fromFile(manual, "");
             Jcpdf.Pdf n10b = jcpdf.fromFile(manual, "");
             Jcpdf.Pdf n10c = jcpdf.fromFile(manual, ""))
        {
            System.out.println("---cpdf_flattenAnnotations()");
            jcpdf.flattenAnnotations(n10, "all", "", "/Link");
            jcpdf.toFile(n10, "testoutputs/10flattened.pdf", false, false);
            System.out.println("---cpdf_copyAnnotations()");
            jcpdf.removeAnnotations(n10b, "all", "", "");
            jcpdf.copyAnnotations(n10, n10b, "all");
            jcpdf.toFile(n10b, "testoutputs/10copyannotations.pdf", false, false);
            System.out.println("---cpdf_addRedactionAnnotation()");
            jcpdf.addRedactionAnnotation(n10c, "1", 100.0, 100.0, 300.0, 200.0, "REDACTED", "Helvetica", 14.0);
            p("annotations on page 1 = %d\n", jcpdf.numAnnots(n10c, 1));
            jcpdf.toFile(n10c, "testoutputs/10redactionannotation.pdf", false, false);
        }

        /* CHAPTER 11. Document Information and Metadata */
        try (Jcpdf.Pdf n11 = jcpdf.fromFile(manual, ""))
        {
            System.out.println("---cpdf_setLanguage()");
            jcpdf.setLanguage(n11, "en-GB");
            System.out.println("---cpdf_getLanguage()");
            p("language = %s\n", jcpdf.getLanguage(n11));
            System.out.println("---cpdf_removeAllMetadata()");
            jcpdf.removeAllMetadata(n11);
            jcpdf.toFile(n11, "testoutputs/11removeallmetadata.pdf", false, false);
            System.out.println("---cpdf_addPageLabelsJSON()");
            String pljson =
                "[{\"labelstyle\": \"UppercaseRoman\", \"labelprefix\": \"Intro-\", "
                + "\"startpage\": 1, \"startvalue\": 1}, "
                + "{\"labelstyle\": \"DecimalArabic\", \"labelprefix\": null, "
                + "\"startpage\": 3, \"startvalue\": 1}]";
            jcpdf.removePageLabels(n11);
            jcpdf.addPageLabelsJSON(n11, pljson.getBytes(StandardCharsets.UTF_8));
            p("label for page 2 = %s\n", jcpdf.getPageLabelStringForPage(n11, 2));
            jcpdf.toFile(n11, "testoutputs/11pagelabelsjson.pdf", false, false);
            System.out.println("---cpdf_signatureInfoJSON()");
            p("signature info: %s\n", str(jcpdf.signatureInfoJSON(n11)));
        }

        /* CHAPTER 12. File Attachments */
        try (Jcpdf.Pdf n12 = jcpdf.fromFile(manual, ""))
        {
            System.out.println("---cpdf_attachFileExtended()");
            jcpdf.attachFileExtended("testinputs/OFL.txt", n12, 0, "Supplement", "The font licence");
            jcpdf.attachFileExtended("testinputs/png.png", n12, 1, "", "");
            jcpdf.toFile(n12, "testoutputs/12attachextended.pdf", false, false);
            System.out.println("---cpdf_getAttachments()");
            for (Jcpdf.Attachment a : jcpdf.getAttachments(n12))
                p("attachment %s, page %d, description '%s', relationship '%s'\n", a.name, a.page,
                  a.description, a.relationship);
        }

        /* CHAPTER 13. Images */
        try (Jcpdf.Pdf n13 = jcpdf.fromFile("testinputs/image.pdf", ""))
        {
            System.out.println("---cpdf_extractImages()");
            jcpdf.extractImages(n13, "all", "testoutputs/13extracted%%%", false, true);
            jcpdf.extractImages(n13, "all", "testoutputs/13extractedmerged%%%", true, false);
            System.out.println("---cpdf_extractSingleImage()");
            jcpdf.extractSingleImage(n13, 5, "testoutputs/13extractedsingle", false);
            System.out.println("---cpdf_processImages()");
            jcpdf.processImages(n13, "all", 100.0, 50.0, 101.0, "None", 0.0, 101.0, 100.0, 0.0, false);
            jcpdf.toFile(n13, "testoutputs/13processimages.pdf", false, false);
        }
        try (Jcpdf.Pdf n13b = jcpdf.fromFile(hellopdf, "");
             Jcpdf.Pdf n13c = jcpdf.fromFile(hellopdf, ""))
        {
            System.out.println("---cpdf_rasterize()");
            jcpdf.rasterize(n13b, "all", "png16m", 72.0);
            jcpdf.toFile(n13b, "testoutputs/13rasterize.pdf", false, false);
            System.out.println("---cpdf_outputImages()");
            jcpdf.outputImages(n13c, "all", "testoutputs/13outputimage%%%.png", "png16m", 72.0);
        }

        /* CHAPTER 15. PDF and JSON */
        System.out.println("---cpdf_pageContentJSON()");
        try (Jcpdf.Pdf n15 = jcpdf.fromFile(hellopdf, ""))
        {
            p("page content JSON length > 0: %d\n", i(jcpdf.pageContentJSON(n15, "all").length > 0));
        }

        /* CHAPTER 16. Optional Content Groups */
        try (Jcpdf.Pdf n16 = jcpdf.fromFile("testinputs/has_ocgs.pdf", ""))
        {
            System.out.println("---cpdf_OCGReplace()");
            jcpdf.OCGReplace(n16, "testinputs/ocgs.json");
            for (String o : jcpdf.getOCGList(n16)) p("OCG: %s\n", o);
            jcpdf.toFile(n16, "testoutputs/16ocgreplace.pdf", false, false);
            System.out.println("---cpdf_OCGRemove()");
            jcpdf.OCGRemove(n16);
            p("OCGs after removal = %d\n", jcpdf.getOCGList(n16).length);
            jcpdf.toFile(n16, "testoutputs/16ocgremove.pdf", false, false);
        }

        /* CHAPTER 17. Creating New PDFs */
        System.out.println("---cpdf_blankDocumentPDFUA()");
        ua1 = jcpdf.blankDocumentPDFUA(Jcpdf.PDFUA1, "PDF/UA-1 Document", Jcpdf.a4portrait, 2);
        jcpdf.toFile(ua1, "testoutputs/17pdfua1.pdf", false, false);
        ua2 = jcpdf.blankDocumentPDFUA(Jcpdf.PDFUA2, "PDF/UA-2 Document", Jcpdf.usletterportrait, 1);
        jcpdf.toFile(ua2, "testoutputs/17pdfua2.pdf", false, false);
        System.out.println("---cpdf_portfolio()");
        try (Jcpdf.Pdf n17 = jcpdf.fromFile(logopdf, ""))
        {
            jcpdf.portfolio(n17, new String[] {hellopdf, "testinputs/png.png"},
                            new String[] {"Source", ""},
                            new String[] {"A hello world PDF", ""});
            jcpdf.toFile(n17, "testoutputs/17portfolio.pdf", false, false);
        }

        /* CHAPTER 19. Miscellaneous */
        try (Jcpdf.Pdf n19 = jcpdf.fromFile(manual, ""))
        {
            System.out.println("---cpdf_containsJavaScript()");
            p("contains JavaScript = %d\n", i(jcpdf.containsJavaScript(n19)));
            System.out.println("---cpdf_removeJavaScript()");
            jcpdf.removeJavaScript(n19);
            System.out.println("---cpdf_removeArticleThreads()");
            jcpdf.removeArticleThreads(n19);
            System.out.println("---cpdf_removePagePiece()");
            jcpdf.removePagePiece(n19);
            System.out.println("---cpdf_removeSearchIndex()");
            jcpdf.removeSearchIndex(n19);
            System.out.println("---cpdf_removeOutputIntents()");
            jcpdf.removeOutputIntents(n19);
            System.out.println("---cpdf_removeWebCapture()");
            jcpdf.removeWebCapture(n19);
            System.out.println("---cpdf_removeProcsets()");
            jcpdf.removeProcsets(n19);
            System.out.println("---cpdf_removeAcroForm()");
            jcpdf.removeAcroForm(n19);
            System.out.println("---cpdf_removeThumbnails()");
            jcpdf.removeThumbnails(n19);
            System.out.println("---cpdf_removePageComments()");
            jcpdf.removePageComments(n19);
            System.out.println("---cpdf_removeMarkedContent()");
            jcpdf.removeMarkedContent(n19, "all");
            jcpdf.toFile(n19, "testoutputs/19removals.pdf", false, false);
            System.out.println("---cpdf_sanitize()");
            try (Jcpdf.Pdf n19b = jcpdf.fromFile("testinputs/has_attachments.pdf", ""))
            {
                jcpdf.sanitize(n19b);
                p("attachments after sanitize = %d\n", jcpdf.getAttachments(n19b).length);
                jcpdf.toFile(n19b, "testoutputs/19sanitize.pdf", false, false);
            }
            System.out.println("---cpdf_getObjJSON()");
            p("/Root/PageMode = %s\n", str(jcpdf.getObjJSON(n19, "/Root/PageMode")));
            System.out.println("---cpdf_replaceObj()");
            jcpdf.replaceObj(n19, "/Root/PageMode", "{\"N\": \"/UseThumbs\"}");
            p("/Root/PageMode = %s\n", str(jcpdf.getObjJSON(n19, "/Root/PageMode")));
            System.out.println("---cpdf_extractStream()");
            try (Jcpdf.Pdf n19s = jcpdf.fromFile(manual, ""))
            {
                byte[] streamdata = jcpdf.extractStream(n19s, "P1/Contents", true);
                p("decompressed page 1 content length > 0: %d\n", i(streamdata.length > 0));
                try
                {
                    Files.write(Paths.get("testoutputs/19stream.txt"), streamdata);
                }
                catch (IOException e)
                {
                    throw new RuntimeException(e);
                }
                System.out.println("---cpdf_replaceStream()");
                jcpdf.replaceStream(n19s, "P1/Contents", "testoutputs/19stream.txt");
                jcpdf.toFile(n19s, "testoutputs/19replacestream.pdf", false, false);
            }
            System.out.println("---cpdf_removeObj()");
            try (Jcpdf.Pdf n19c = jcpdf.fromFile(hellopdf, ""))
            {
                jcpdf.removeObj(n19c, "1");
            }
        }
    }

    static void chapter20(Jcpdf jcpdf) throws Jcpdf.CpdfError
    {
        System.out.println("***** CHAPTER 20. Accessibility (PDF/UA)");
        System.out.println("---cpdf_verifyJSON()");
        p("PDF/UA-1 verification of blank PDF/UA-1 document: %s\n", str(jcpdf.verifyJSON(ua1, "")));
        try (Jcpdf.Pdf n20 = jcpdf.fromFile(manual, ""))
        {
            p("PDF/UA-1 verification of manual has failures: %d\n", i(jcpdf.verifyJSON(n20, "").length > 5));
            System.out.println("---cpdf_markAs()");
            jcpdf.markAs(n20, Jcpdf.PDFUA1);
            jcpdf.toFile(n20, "testoutputs/20markas.pdf", false, false);
            System.out.println("---cpdf_removeMark()");
            jcpdf.removeMark(n20);
            jcpdf.toFile(n20, "testoutputs/20removemark.pdf", false, false);
            System.out.println("---cpdf_extractStructTree()");
            byte[] stdata = jcpdf.extractStructTree(ua1);
            p("structure tree JSON length > 0: %d\n", i(stdata.length > 0));
            System.out.println("---cpdf_replaceStructTree()");
            jcpdf.replaceStructTree(ua1, stdata);
            jcpdf.toFile(ua1, "testoutputs/20replacestructtree.pdf", false, false);
            System.out.println("---cpdf_removeStructTree()");
            jcpdf.removeStructTree(ua2);
            jcpdf.toFile(ua2, "testoutputs/20removestructtree.pdf", false, false);
            System.out.println("---cpdf_markAsArtifact()");
            jcpdf.markAsArtifact(n20);
            jcpdf.toFile(n20, "testoutputs/20markasartifact.pdf", false, false);
        }
        ua1.close();
        ua2.close();
    }

    static void chapter21(Jcpdf jcpdf) throws Jcpdf.CpdfError
    {
        System.out.println("***** CHAPTER 21. Redaction");
        try (Jcpdf.Pdf n21 = jcpdf.fromFile(manual, "");
             Jcpdf.Pdf n21b = jcpdf.fromFile(manual, "");
             Jcpdf.Pdf n21c = jcpdf.fromFile("testinputs/has_attachments.pdf", "");
             Jcpdf.Pdf n21d = jcpdf.fromFile(manual, ""))
        {
            System.out.println("---cpdf_redactReset()");
            jcpdf.redactReset();
            System.out.println("---cpdf_redactSetSpecs()");
            jcpdf.redactSetSpecs("remove,touches", "remove", "remove", "chop", "remove");
            error(() -> jcpdf.redactSetSpecs("bad", "leave", "leave", "leave", "leave"), true);
            System.out.println("---cpdf_redactSetLinkSpecs()");
            jcpdf.redactSetLinkSpecs("remove,touches", "remove,touches", "leave");
            System.out.println("---cpdf_redactSetAppearance()");
            jcpdf.redactSetAppearance(true, 1.0, 0.0, 0.0, false, 1.0, 1.0, false);
            System.out.println("---cpdf_redactSetInvert()");
            jcpdf.redactSetInvert(false);
            System.out.println("---cpdf_redactShape()");
            jcpdf.redactShape(n21, "1", "50 400 500 200");
            jcpdf.toFile(n21, "testoutputs/21redactshape.pdf", false, false);
            System.out.println("---cpdf_redactPages()");
            jcpdf.redactPages(n21, "2");
            jcpdf.toFile(n21, "testoutputs/21redactpages.pdf", false, false);
            System.out.println("---cpdf_redactSetApplyAppearance()");
            jcpdf.redactSetApplyAppearance(true);
            System.out.println("---cpdf_redactApply()");
            jcpdf.addRedactionAnnotation(n21b, "1", 100.0, 100.0, 400.0, 300.0, "REDACTED", "Helvetica", 14.0);
            jcpdf.redactApply(n21b, "1");
            p("annotations on page 1 after apply = %d\n", jcpdf.numAnnots(n21b, 1));
            jcpdf.toFile(n21b, "testoutputs/21redactapply.pdf", false, false);
            System.out.println("---cpdf_redactApplyType()");
            jcpdf.redactApplyType(n21b, "all", "Link");
            jcpdf.toFile(n21b, "testoutputs/21redactapplytype.pdf", false, false);
            System.out.println("---cpdf_redactSetSanitize()");
            jcpdf.redactSetSanitize(true);
            jcpdf.redactPages(n21c, "1");
            jcpdf.toFile(n21c, "testoutputs/21redactsanitize.pdf", false, false);
            jcpdf.redactReset();
            System.out.println("---cpdf_showBoundingBoxes()");
            jcpdf.showBoundingBoxes(n21d, "1");
            jcpdf.toFile(n21d, "testoutputs/21showboundingboxes.pdf", false, false);
        }
    }

    public static void main(String[] args)
    {
        try
        {
            Jcpdf jcpdf = new Jcpdf();
            chapter0(jcpdf);
            chapter1(jcpdf);
            chapter2(jcpdf);
            chapter3(jcpdf);
            chapter5(jcpdf);
            chapter6(jcpdf);
            chapter8(jcpdf);
            chapter9(jcpdf);
            chapter10(jcpdf);
            chapter11(jcpdf);
            chapter12(jcpdf);
            chapter13(jcpdf);
            chapter14(jcpdf);
            chapter15(jcpdf);
            chapter16(jcpdf);
            chapter17(jcpdf);
            chapter18(jcpdf);
            chapter19(jcpdf);
            newFunctions(jcpdf);
            chapter20(jcpdf);
            chapter21(jcpdf);
        }
        catch (Jcpdf.CpdfError e)
        {
            System.out.println("CpdfError: " + e.getMessage());
            System.exit(2);
        }
    }
}
