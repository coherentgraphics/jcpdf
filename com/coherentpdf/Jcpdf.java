package com.coherentpdf;
import java.nio.charset.StandardCharsets;

/** The Coherent PDF Library for Java */
public class Jcpdf {

    /** Create a new instance of the Jcpdf library. You must use <code>{@link
     #startup() startup()}</code> too, before calling any other function.*/
    public Jcpdf()
    {
      System.loadLibrary("jcpdf");
    }

    /** Any function in this library may raise the <code>CpdfError</code>
     exception, which carries a string describing the nature of the problem. */
    public static class CpdfError extends Exception
    {
      /** Build an error carrying the given message.
       @param errorMessage the message */
      public CpdfError(String errorMessage)
      {
        super(errorMessage);
      }
    }

    /** A PDF document

    <p>Use the <code>try</code> keyword, or call <code>close()</code> to make
    sure PDFs are deallocated. */
    public class Pdf implements AutoCloseable
    {
      int pdf = -1;
      private Pdf(int pdf)
      {
        this.pdf = pdf;
      }
      /** Deallocates the PDF. It may not be used afterward. */
      public void close()
      {
        if (pdf != -1) deletePdf(pdf);
        pdf = -1;
      }
    }

    // Work around JNI's horrible "modified UTF-8" by passing and receiving
    // Strings, where needed, as byte arrays in UTF8.
    static String decodeUTF8(byte[] bytes) { return new String(bytes, StandardCharsets.UTF_8); }
    static byte[] encodeUTF8(String string) { return string.getBytes(StandardCharsets.UTF_8); }

    static byte[][] encodeUTF8s(String[] strings)
    {
        byte[][] r = new byte[strings.length][];
        for (int x = 0; x < strings.length; x++) r[x] = encodeUTF8(strings[x]);
        return r;
    }

    static String[] decodeUTF8s(Object strings)
    {
        Object[] bs = (Object[]) strings;
        String[] r = new String[bs.length];
        for (int x = 0; x < bs.length; x++) r[x] = decodeUTF8((byte[]) bs[x]);
        return r;
    }

    /* Page ranges */

    /** Functions which operate on some of the pages of a document take a page
    range: a string such as <code>"1-12,18-end"</code>, interpreted with
    respect to the document in question. Here is the syntax:

    <ul>
    <li>A range must contain no spaces.</li>
    <li>A dash (<code>-</code>) defines ranges, e.g. <code>1-5</code> or
    <code>6-3</code>.</li>
    <li>A comma (<code>,</code>) allows one to specify several ranges, e.g.
    <code>1-2,4-5</code>.</li>
    <li>The word <code>end</code> represents the last page number.</li>
    <li>The words <code>odd</code> and <code>even</code> can be used in place
    of or at the end of a page range to restrict to just the odd or even
    pages.</li>
    <li>The words <code>portrait</code> and <code>landscape</code> can be used
    in place of or at the end of a page range to restrict to just those pages
    which are portrait or landscape. Note that the meaning of "portrait" and
    "landscape" does not take account of any viewing rotation in place (use
    {@link #upright(Pdf, String) upright} first, if required). A page with
    equal width and height is considered neither portrait nor landscape.</li>
    <li>The word <code>reverse</code> is the same as
    <code>end-1</code>.</li>
    <li>The word <code>all</code> is the same as <code>1-end</code>.</li>
    <li>A range must contain no spaces.</li>
    <li>A tilde (<code>~</code>) defines a page number counting from the end
    of the document rather than the beginning. Page <code>~1</code> is the
    last page, <code>~2</code> the penultimate page etc.</li>
    </ul>

    <p>A range which refers to pages which do not exist in the document is an
    error. Use {@link #parsePagespec(Pdf, String) parsePagespec} to find the
    page numbers a range describes, and this function to build a range from
    page numbers.

    @param pages page numbers
    @return a page range such as <code>"1,2,5"</code> */
    public static String pageRange(int[] pages)
    {
        StringBuilder sb = new StringBuilder();
        for (int x = 0; x < pages.length; x++)
        {
            if (x > 0) sb.append(',');
            sb.append(pages[x]);
        }
        return sb.toString();
    }

    /** Builds the page range containing all page numbers from one page number
    to another. See {@link #pageRange(int[]) pageRange} for the syntax of page
    ranges.
    @param from page number to begin at (inclusive)
    @param to page number to end at (inclusive)
    @return a page range such as <code>"3-7"</code> */
    public static String range(int from, int to)
    {
        return from + "-" + to;
    }

    // Enumerations

    /** Permission: cannot edit the document */
    public static final int noEdit = 0;
    /** Permission: cannot print the document */
    public static final int noPrint = 1;
    /** Permission: cannot copy the document */
    public static final int noCopy = 2;
    /** Permission: cannot annotate the document */
    public static final int noAnnot = 3;
    /** Permission: cannot edit forms in the document */
    public static final int noForms = 4;
    /** Permission: cannot extract information */
    public static final int noExtract = 5;
    /** Permission: cannot assemble into a bigger document */
    public static final int noAssemble = 6;
    /** Permission: cannot print high quality */
    public static final int noHqPrint = 7;

    /** Encryption method: 40 bit RC4 encryption */
    public static final int pdf40bit = 0;
    /** Encryption method: 128 bit RC4 encryption */
    public static final int pdf128bit = 1;
    /** Encryption method: 128 bit AES encryption, do not encrypt metadata */
    public static final int aes128bitfalse = 2;
    /** Encryption method: 128 bit AES encryption, encrypt metadata */
    public static final int aes128bittrue = 3;
    /** Encryption method: Deprecated. Do not use for new files */
    public static final int aes256bitfalse = 4;
    /** Encryption method: Deprecated. Do not use for new files */
    public static final int aes256bittrue = 5;
    /** Encryption method: 256 bit AES encryption, do not encrypt metadata */
    public static final int aes256bitisofalse = 6;
    /** Encryption method: 256 bit AES encryption, encrypt metadata */
    public static final int aes256bitisotrue = 7;

    /** Page label style: 1, 2, 3... */
    public static final int decimalArabic = 0;
    /** Page label style: I, II, III... */
    public static final int uppercaseRoman = 1;
    /** Page label style: i, ii, iii... */
    public static final int lowercaseRoman = 2;
    /** Page label style: A, B, C... */
    public static final int uppercaseLetters = 3;
    /** Page label style: a, b, c...*/
    public static final int lowercaseLetters = 4;
    /** Page label style: no number, just the prefix */
    public static final int noLabelPrefixOnly = 5;

    /** Layout: single page */
    public static final int singlePage = 0;
    /** Layout: one column */
    public static final int oneColumn = 1;
    /** Layout: two column left */
    public static final int twoColumnLeft = 2;
    /** Layout: two column right */
    public static final int twoColumnRight = 3;
    /** Layout: two page left */
    public static final int twoPageLeft = 4;
    /** Layout: two page right */
    public static final int twoPageRight = 5;

    /** Page mode: use none */
    public static final int useNone = 0;
    /** Page mode: use outlines */
    public static final int useOutlines = 1;
    /** Page mode: use thumbs */
    public static final int useThumbs = 2;
    /** Page mode: use OC */
    public static final int useOC = 3;
    /** Page mode: use Attachments */
    public static final int useAttachments = 4;

    /** Paper size: A0 Portrait */
    public static final int a0portrait = 0;
    /** Paper size: A1 Portrait */
    public static final int a1portrait = 1;
    /** Paper size: A2 Portrait */
    public static final int a2portrait = 2;
    /** Paper size: A3 Portrait */
    public static final int a3portrait = 3;
    /** Paper size: A4 Portrait */
    public static final int a4portrait = 4;
    /** Paper size: A5 Portrait */
    public static final int a5portrait = 5;
    /** Paper size: A0 Landscape */
    public static final int a0landscape = 6;
    /** Paper size: A1 Landscape */
    public static final int a1landscape = 7;
    /** Paper size: A2 Landscape */
    public static final int a2landscape = 8;
    /** Paper size: A3 Landscape */
    public static final int a3landscape = 9;
    /** Paper size: A4 Landscape */
    public static final int a4landscape = 10;
    /** Paper size: A5 Landscape */
    public static final int a5landscape = 11;
    /** Paper size: US Letter Portrait */
    public static final int usletterportrait = 12;
    /** Paper size: US Letter Landscape */
    public static final int usletterlandscape = 13;
    /** Paper size: US Legal Portrait */
    public static final int uslegalportrait = 14;
    /** Paper size: US Legal Landscape */
    public static final int uslegallandscape = 15;

    /** Standard font: Times Roman */
    public static final String timesRoman = "Times-Roman";
    /** Standard font: Times Bold */
    public static final String timesBold = "Times-Bold";
    /** Standard font: Times Italic */
    public static final String timesItalic = "Times-Italic";
    /** Standard font: Times Bold Italic */
    public static final String timesBoldItalic = "Times-BoldItalic";
    /** Standard font: Helvetica */
    public static final String helvetica = "Helvetica";
    /** Standard font: Helvetica Bold */
    public static final String helveticaBold = "Helvetica-Bold";
    /** Standard font: Helvetica Oblique */
    public static final String helveticaOblique = "Helvetica-Oblique";
    /** Standard font: Helvetica Bold Oblique */
    public static final String helveticaBoldOblique = "Helvetica-BoldOblique";
    /** Standard font: Courier */
    public static final String courier = "Courier";
    /** Standard font: Courier Bold */
    public static final String courierBold = "Courier-Bold";
    /** Standard font: Courier Oblique */
    public static final String courierOblique = "Courier-Oblique";
    /** Standard font: Courier Bold Oblique */
    public static final String courierBoldOblique = "Courier-BoldOblique";

    /** Position anchor: absolute centre. Takes two numbers, x and y. */
    public static final int posCentre = 0;
    /** Position anchor: absolute left. Takes two numbers, x and y. */
    public static final int posLeft = 1;
    /** Position anchor: absolute right. Takes two numbers, x and y. */
    public static final int posRight = 2;
    /** Position anchor: the top centre of the page.
    Takes one number - distance from top. Second number ignored. */
    public static final int top = 3;
    /** Position anchor: the top left of the page.
    Takes one numbers - distance from top left. Second number ignored. */
    public static final int topLeft = 4;
    /** Position anchor: the top right of the page.
    Takes one number - distance from top right. Second number ignored. */
    public static final int topRight = 5;
    /** Position anchor: the left hand side of the page, halfway down.
    Takes one number - distance from left middle. Second number ignored. */
    public static final int left = 6;
    /** Position anchor: the bottom left of the page.
    Takes one number - distance from bottom left. Second number ignored. */
    public static final int bottomLeft = 7;
    /** Position anchor: the bottom middle of the page.
    Takes one number - distance from bottom middle. Second number ignored. */
    public static final int bottom = 8;
    /** Position anchor: the bottom right of the page.
    Takes one number - distance from bottom right. Second number ignored. */
    public static final int bottomRight = 9;
    /** Position anchor: the right hand side of the page, halfway down.
    Takes one number - distance from right middle. Second number ignored. */
    public static final int right = 10;
    /** Position anchor: diagonal, bottom left to top right.
    Takes no numbers. Both numbers ignored. */
    public static final int diagonal = 11;
    /** Position anchor: diagonal, top left to bottom right.
    Takes no numbers. Both numbers ignored. */
    public static final int reverseDiagonal = 12;

    /** Justification: left */
    public static final int leftJustify = 0;
    /** Justification: centre */
    public static final int centreJustify = 1;
    /** Justification: right */
    public static final int rightJustify = 2;
    /** Justification: right. Misspelt: use {@link #rightJustify
    rightJustify}. */
    @Deprecated
    public static final int rightJusitfy = 2;

    /** PDF/UA subformat: PDF/UA-1 */
    public static final int PDFUA1 = 0;
    /** PDF/UA subformat: PDF/UA-2 */
    public static final int PDFUA2 = 1;

    /** Line cap: butt */
    public static final int capButt = 0;
    /** Line cap: round */
    public static final int capRound = 1;
    /** Line cap: square */
    public static final int capSquare = 2;

    /** Line join: miter */
    public static final int joinMiter = 0;
    /** Line join: round */
    public static final int joinRound = 1;
    /** Line join: bevel */
    public static final int joinBevel = 2;

    /* CHAPTER 0. Preliminaries */

    native void deletePdf(int pdf);

    /** Initialises the library. Must be called before any other function.
    @throws CpdfError if the library cannot be initialised */
    public native void startup() throws CpdfError;

    native byte[] Xversion() throws CpdfError;

    /** Returns a string giving the version number of the cpdf library.
    @return the version
    @throws CpdfError on error */
    public String version() throws CpdfError
    {
        return decodeUTF8(Xversion());
    }

    /** Sets fast mode. Some operations have a fast mode. The default is 'slow'
    mode, which works even on old-fashioned files. For more details, see
    section 1.13 of the CPDF manual. This function sets the mode to fast
    globally.
    @throws CpdfError on error */
    public native void setFast() throws CpdfError;

    /** Sets slow mode. Some operations have a fast mode. The default is 'slow'
    mode, which works even on old-fashioned files. For more details, see
    section 1.13 of the CPDF manual. This function sets the mode to slow
    globally.
    @throws CpdfError on error */
    public native void setSlow() throws CpdfError;

    /** Calling this function with a true argument sets embedding for the
    Standard 14 fonts. You must also set the directory to load them from with
    {@link #embedStd14Dir(String) embedStd14Dir}. Default value: false.
    @param embed embed the standard 14 fonts
    @throws CpdfError on error */
    public native void embedStd14(boolean embed) throws CpdfError;

    native void XembedStd14Dir(byte[] dir) throws CpdfError;

    /** Sets the directory to load Standard 14 fonts for embedding.
    @param dir directory name
    @throws CpdfError on error */
    public void embedStd14Dir(String dir) throws CpdfError
    {
        XembedStd14Dir(encodeUTF8(dir));
    }

    /** Calling this function with a true argument makes operations which can
    do so (stamping, combining pages, imposition, adding text, tables of
    contents, text-to-PDF, image-to-PDF) preserve or create PDF/UA structure
    trees, as cpdf's <code>-process-struct-trees</code>. Default: false.
    @param process process structure trees
    @throws CpdfError on error */
    public native void setProcessStructTrees(boolean process) throws CpdfError;

    /** Prints some information about resource usage. This can be used to
    detect if PDFs are being deallocated properly. Contrary to its name, it
    may be run at any time.
    @throws CpdfError on error */
    public native void onExit() throws CpdfError;

    /* CHAPTER 1. Basics */

    native Pdf XfromFile(byte[] filename, byte[] userpw) throws CpdfError;

    /** Loads a PDF document from a file. Supply a user password (possibly
    blank) in case the file is encrypted. It won't be decrypted, but sometimes
    the password is needed just to load the file.
    @param filename file name
    @param userpw user password
    @return the PDF document
    @throws CpdfError on error */
    public Pdf fromFile(String filename, String userpw) throws CpdfError
    {
        return XfromFile(encodeUTF8(filename), encodeUTF8(userpw));
    }

    native Pdf XfromFileLazy(byte[] filename, byte[] userpw) throws CpdfError;

    /** Loads a PDF document from a file, doing only minimal parsing. The
    objects will be read and parsed when they are actually needed. Use this
    when the whole file won't be required. Also supply a user password
    (possibly blank) in case the file is encrypted. It won't be decrypted, but
    sometimes the password is needed just to load the file.
    @param filename file name
    @param userpw user password
    @return the PDF document
    @throws CpdfError on error */
    public Pdf fromFileLazy(String filename, String userpw) throws CpdfError
    {
        return XfromFileLazy(encodeUTF8(filename), encodeUTF8(userpw));
    }

    native Pdf XfromMemory(byte[] data, byte[] userpw) throws CpdfError;

    /** Loads a PDF document from memory. Supply a user password (possibly
    blank) in case the file is encrypted. It won't be decrypted, but sometimes
    the password is needed just to load the file.
    @param data byte array containing the PDF file
    @param userpw user password
    @return the PDF document
    @throws CpdfError on error */
    public Pdf fromMemory(byte[] data, String userpw) throws CpdfError
    {
        return XfromMemory(data, encodeUTF8(userpw));
    }

    native Pdf XfromMemoryLazy(byte[] data, byte[] userpw) throws CpdfError;

    /** Loads a file from memory and the user password, but lazily like {@link
    #fromFileLazy(String, String) fromFileLazy}. The caller must use {@link
    #fromMemoryLazyRelease(byte[]) fromMemoryLazyRelease} to free the memory.
    It must not free the memory until the PDF is also gone.
    @param data byte array containing the PDF file
    @param userpw user password
    @return the PDF document
    @throws CpdfError on error */
    public Pdf fromMemoryLazy(byte[] data, String userpw) throws CpdfError
    {
        return XfromMemoryLazy(data, encodeUTF8(userpw));
    }

    /** Releases memory returned from <code>{@link #fromMemoryLazy(byte[],
    String) fromMemoryLazy}</code>
    @param data byte array previously passed to {@link #fromMemoryLazy(byte[],
    String) fromMemoryLazy}
    @throws CpdfError on error */
    public native void fromMemoryLazyRelease(byte[] data) throws CpdfError;

    /** Replaces one PDF with another: the first is deleted, and the second
    takes its place. The second may not be used again.
    @param a PDF document to replace
    @param b PDF document to replace it with
    @throws CpdfError on error */
    public native void replacePdf(Pdf a, Pdf b) throws CpdfError;

    /** Returns the numbers of the currently allocated PDFs. This can be used
    to detect if PDFs are being deallocated properly.
    @return the numbers of the currently allocated PDFs
    @throws CpdfError on error */
    public native int[] enumeratePDFs() throws CpdfError;

    /** Converts a figure in centimetres to points (72 points to 1 inch).
    @param f figure in centimetres
    @return figure in points
    @throws CpdfError on error */
    public native double ptOfCm(double f) throws CpdfError;

    /** Converts a figure in millimetres to points (72 points to 1 inch).
    @param f figure in millimetres
    @return figure in points
    @throws CpdfError on error */
    public native double ptOfMm(double f) throws CpdfError;

    /** Converts a figure in inches to points (72 points to 1 inch).
    @param f figure in inches
    @return figure in points
    @throws CpdfError on error */
    public native double ptOfIn(double f) throws CpdfError;

    /** Converts a figure in points to centimetres (72 points to 1 inch).
    @param f figure in points
    @return figure in centimetres
    @throws CpdfError on error */
    public native double cmOfPt(double f) throws CpdfError;

    /** Converts a figure in points to millimetres (72 points to 1 inch).
    @param f figure in points
    @return figure in millimetres
    @throws CpdfError on error */
    public native double mmOfPt(double f) throws CpdfError;

    /** Converts a figure in points to inches (72 points to 1 inch).
    @param f figure in points
    @return figure in inches
    @throws CpdfError on error */
    public native double inOfPt(double f) throws CpdfError;

    native int[] XparsePagespec(Pdf pdf, byte[] range) throws CpdfError;

    /** Returns the page numbers which a page range such as
    <code>"1,2,6-end"</code> describes for a given PDF. See {@link
    #pageRange(int[]) pageRange} for the syntax of page ranges.
    @param pdf PDF document
    @param range page range
    @return the page numbers
    @throws CpdfError on error */
    public int[] parsePagespec(Pdf pdf, String range) throws CpdfError
    {
        return XparsePagespec(pdf, encodeUTF8(range));
    }

    native boolean XvalidatePagespec(byte[] range) throws CpdfError;

    /** Returns true if the page range is syntactically valid. It is not
    checked against any particular document.
    @param range page range
    @return true if valid
    @throws CpdfError on error */
    public boolean validatePagespec(String range) throws CpdfError
    {
        return XvalidatePagespec(encodeUTF8(range));
    }

    /** Returns the number of pages in a PDF.
    @param pdf PDF document
    @return the number of pages
    @throws CpdfError on error */
    public native int pages(Pdf pdf) throws CpdfError;

    native int XpagesFast(byte[] userpw, byte[] filename) throws CpdfError;

    /** Returns the number of pages in a given PDF, with given user password.
    It tries to do this as fast as possible, without loading the whole file.
    @param userpw user password
    @param filename file name
    @return the number of pages
    @throws CpdfError on error */
    public int pagesFast(String userpw, String filename) throws CpdfError
    {
        return XpagesFast(encodeUTF8(userpw), encodeUTF8(filename));
    }

    native void XtoFile(Pdf pdf, byte[] filename, boolean linearize,
                        boolean make_id)
        throws CpdfError;

    /** Writes the PDF document to a given filename. If <code>linearize</code>
    is <code>true</code>, it will be linearized. If it cannot be linearized,
    it is written without linearization. If <code>make_id</code> is
    <code>true</code>, it will be given a new ID.

    <p>It is safe to write to a file which was read from (even lazily): the
    output is then written to a temporary file, and copied over the original
    only once it is complete.

    <p>NB: Unlike with the command line tool, cpdf, streams decompressed during
    processing will not automatically be compressed when writing. Call {@link
    #compress(Pdf) compress} first.
    @param pdf PDF document
    @param filename file name
    @param linearize linearize
    @param make_id make new ID
    @throws CpdfError on error */
    public void toFile(Pdf pdf, String filename, boolean linearize,
                       boolean make_id)
        throws CpdfError
    {
        XtoFile(pdf, encodeUTF8(filename), linearize, make_id);
    }

    native void XtoFileExt(Pdf pdf, byte[] filename, boolean linearize,
                           boolean make_id, boolean preserve_objstm,
                           boolean generate_objstm, boolean compress_objstm)
        throws CpdfError;

    /** Writes the PDF document to a given filename, with extra parameters. If
    <code>make_id</code> is true, it will be given a new ID. If
    <code>preserve_objstm</code> is true, existing object streams will be
    preserved. If <code>generate_objstm</code> is true, object streams will be
    generated even if not originally present. If <code>compress_objstm</code>
    is true, object streams will be compressed (what we usually want). When
    linearizing, object streams are used if <code>generate_objstm</code> is
    true, or if <code>preserve_objstm</code> is true and the file had them.
    WARNING: the pdf argument will be invalid after this call, and should be
    discarded.
    @param pdf PDF document
    @param filename file name
    @param linearize linearize
    @param make_id make new ID
    @param preserve_objstm preserve object streams
    @param generate_objstm generate new object streams
    @param compress_objstm compress object streams
    @throws CpdfError on error */
    public void toFileExt(Pdf pdf, String filename, boolean linearize,
                          boolean make_id, boolean preserve_objstm,
                          boolean generate_objstm, boolean compress_objstm)
        throws CpdfError
    {
        XtoFileExt(pdf, encodeUTF8(filename), linearize, make_id,
                   preserve_objstm, generate_objstm, compress_objstm);
    }

    /** Writes a PDF document and returns it as an array of bytes.

    <p>NB: Unlike with the command line tool, cpdf, streams decompressed during
    processing will not automatically be compressed when writing. Call {@link
    #compress(Pdf) compress} first.
    @param pdf PDF document
    @param linearize linearize
    @param make_id make new ID
    @return the PDF file
    @throws CpdfError on error */
    public native byte[] toMemory(Pdf pdf, boolean linearize, boolean make_id)
        throws CpdfError;

    /** Writes a PDF document and returns it as an array of bytes, with the
    object stream options of {@link #toFileExt(Pdf, String, boolean, boolean,
    boolean, boolean, boolean) toFileExt}.
    @param pdf PDF document
    @param linearize linearize
    @param make_id make new ID
    @param preserve_objstm preserve object streams
    @param generate_objstm generate new object streams
    @param compress_objstm compress object streams
    @return the PDF file
    @throws CpdfError on error */
    public native byte[] toMemoryExt(Pdf pdf, boolean linearize,
                                     boolean make_id, boolean preserve_objstm,
                                     boolean generate_objstm,
                                     boolean compress_objstm)
        throws CpdfError;

    native int XpagesFastMemory(byte[] userpw, byte[] data) throws CpdfError;

    /** Returns the number of pages in a given PDF held in memory, with given
    user password. It tries to do this as fast as possible, without loading
    the whole file.
    @param userpw user password
    @param data byte array containing the PDF file
    @return the number of pages
    @throws CpdfError on error */
    public int pagesFastMemory(String userpw, byte[] data) throws CpdfError
    {
        return XpagesFastMemory(encodeUTF8(userpw), data);
    }

    /** Returns <code>true</code> if a document is encrypted,
    <code>false</code> otherwise.
    @param pdf PDF document
    @return true if encrypted
    @throws CpdfError on error */
    public native boolean isEncrypted(Pdf pdf) throws CpdfError;

    native void XdecryptPdf(Pdf pdf, byte[] userpw) throws CpdfError;

    /** Attempts to decrypt a PDF using the given user password. An exception
    is raised if the decryption fails.
    @param pdf PDF document
    @param userpw user password
    @throws CpdfError on error */
    public void decryptPdf(Pdf pdf, String userpw) throws CpdfError
    {
        XdecryptPdf(pdf, encodeUTF8(userpw));
    }

    native void XdecryptPdfOwner(Pdf pdf, byte[] ownerpw) throws CpdfError;

    /** Attempts to decrypt a PDF using the given owner password. Raises an
    exception if the decryption fails.
    @param pdf PDF document
    @param ownerpw owner password
    @throws CpdfError on error */
    public void decryptPdfOwner(Pdf pdf, String ownerpw) throws CpdfError
    {
        XdecryptPdfOwner(pdf, encodeUTF8(ownerpw));
    }

    native void XtoFileEncrypted(Pdf pdf, int encryption_method,
                                 int[] permissions, byte[] owner_password,
                                 byte[] user_password, boolean linearize,
                                 boolean makeid, byte[] filename)
        throws CpdfError;

    /** Writes a PDF document as encrypted. The encryption method and
    permissions are drawn from Jcpdf's fields, documented above.
    @param pdf PDF document
    @param encryption_method encryption method, e.g
      {@link #aes256bitisofalse aes256bitisofalse}
    @param permissions array of permissions e.g {@link #noEdit noEdit}
    @param owner_password owner password
    @param user_password user password
    @param linearize linearize
    @param makeid make new ID
    @param filename file name
    @throws CpdfError on error */
    public void toFileEncrypted(Pdf pdf, int encryption_method,
                                int[] permissions, String owner_password,
                                String user_password, boolean linearize,
                                boolean makeid, String filename)
        throws CpdfError
    {
        XtoFileEncrypted(pdf, encryption_method, permissions,
                         encodeUTF8(owner_password), encodeUTF8(user_password),
                         linearize, makeid, encodeUTF8(filename));
    }

    native void XtoFileEncryptedExt(Pdf pdf, int encryption_method,
                                    int[] permissions, byte[] owner_password,
                                    byte[] user_password, boolean linearize,
                                    boolean makeid, boolean preserve_objstm,
                                    boolean generate_objstm,
                                    boolean compress_objstm, byte[] filename)
        throws CpdfError;

    /** Writes a file as encrypted with extra parameters. WARNING: the pdf
    argument will be invalid after this call, and should be discarded.
    @param pdf PDF document
    @param encryption_method encryption method, e.g
      {@link #aes256bitisofalse aes256bitisofalse}
    @param permissions array of permissions e.g {@link #noEdit noEdit}
    @param owner_password owner password
    @param user_password user password
    @param linearize linearize
    @param makeid make new ID
    @param preserve_objstm preserve existing object streams
    @param generate_objstm generate new object streams
    @param compress_objstm compress object streams
    @param filename file name
    @throws CpdfError on error */
    public void toFileEncryptedExt(Pdf pdf, int encryption_method,
                                   int[] permissions, String owner_password,
                                   String user_password, boolean linearize,
                                   boolean makeid, boolean preserve_objstm,
                                   boolean generate_objstm,
                                   boolean compress_objstm, String filename)
        throws CpdfError
    {
        XtoFileEncryptedExt(pdf, encryption_method, permissions,
                            encodeUTF8(owner_password),
                            encodeUTF8(user_password),
                            linearize, makeid, preserve_objstm,
                            generate_objstm, compress_objstm,
                            encodeUTF8(filename));
    }

    native byte[] XtoMemoryEncrypted(Pdf pdf, int encryption_method,
                                     int[] permissions, byte[] owner_password,
                                     byte[] user_password, boolean linearize,
                                     boolean makeid)
        throws CpdfError;

    /** Writes a PDF document as encrypted, returning it as an array of bytes.
    @param pdf PDF document
    @param encryption_method encryption method, e.g
      {@link #aes256bitisofalse aes256bitisofalse}
    @param permissions array of permissions e.g {@link #noEdit noEdit}
    @param owner_password owner password
    @param user_password user password
    @param linearize linearize
    @param makeid make new ID
    @return the PDF file
    @throws CpdfError on error */
    public byte[] toMemoryEncrypted(Pdf pdf, int encryption_method,
                                    int[] permissions, String owner_password,
                                    String user_password, boolean linearize,
                                    boolean makeid)
        throws CpdfError
    {
        return XtoMemoryEncrypted(pdf, encryption_method, permissions,
                                  encodeUTF8(owner_password),
                                  encodeUTF8(user_password), linearize,
                                  makeid);
    }

    native byte[] XtoMemoryEncryptedExt(Pdf pdf, int encryption_method,
                                        int[] permissions,
                                        byte[] owner_password,
                                        byte[] user_password,
                                        boolean linearize, boolean makeid,
                                        boolean preserve_objstm,
                                        boolean generate_objstm,
                                        boolean compress_objstm)
        throws CpdfError;

    /** Writes a PDF document as encrypted, returning it as an array of bytes,
    with the object stream options of {@link #toFileEncryptedExt(Pdf, int,
    int[], String, String, boolean, boolean, boolean, boolean, boolean,
    String) toFileEncryptedExt}.
    @param pdf PDF document
    @param encryption_method encryption method, e.g
      {@link #aes256bitisofalse aes256bitisofalse}
    @param permissions array of permissions e.g {@link #noEdit noEdit}
    @param owner_password owner password
    @param user_password user password
    @param linearize linearize
    @param makeid make new ID
    @param preserve_objstm preserve existing object streams
    @param generate_objstm generate new object streams
    @param compress_objstm compress object streams
    @return the PDF file
    @throws CpdfError on error */
    public byte[] toMemoryEncryptedExt(Pdf pdf, int encryption_method,
                                       int[] permissions,
                                       String owner_password,
                                       String user_password, boolean linearize,
                                       boolean makeid, boolean preserve_objstm,
                                       boolean generate_objstm,
                                       boolean compress_objstm)
        throws CpdfError
    {
        return XtoMemoryEncryptedExt(pdf, encryption_method, permissions,
                                     encodeUTF8(owner_password),
                                     encodeUTF8(user_password), linearize,
                                     makeid, preserve_objstm, generate_objstm,
                                     compress_objstm);
    }

    /** Returns <code>true</code> if the given permission (restriction) such as
    {@link #noEdit noEdit} is present.
    @param pdf PDF document
    @param permission permission
    @return true if the permission is present
    @throws CpdfError on error */
    public native boolean hasPermission(Pdf pdf, int permission)
        throws CpdfError;

    /** Returns the encryption method currently in use on a document, such as
    {@link #aes256bitisofalse aes256bitisofalse}.
    @param pdf PDF document
    @return the encryption method
    @throws CpdfError on error */
    public native int encryptionKind(Pdf pdf) throws CpdfError;

    native int XnumberRevisions(byte[] filename) throws CpdfError;

    /** Returns the number of revisions in a PDF file. A PDF with no
    incremental updates has one revision.
    @param filename file name
    @return the number of revisions
    @throws CpdfError on error */
    public int numberRevisions(String filename) throws CpdfError
    {
        return XnumberRevisions(encodeUTF8(filename));
    }

    native Pdf XfromFileRevision(byte[] filename, byte[] userpw, int revision)
        throws CpdfError;

    /** Loads a given revision of a PDF file, counting from 1 (the earliest).
    @param filename file name
    @param userpw user password
    @param revision revision number
    @return the PDF document
    @throws CpdfError on error */
    public Pdf fromFileRevision(String filename, String userpw, int revision)
        throws CpdfError
    {
        return XfromFileRevision(encodeUTF8(filename), encodeUTF8(userpw),
                                 revision);
    }

    native void XsetToolPath(byte[] tool, byte[] path) throws CpdfError;

    /** Sets the path to an external tool used by some functions. Tools are
    <code>"gs"</code> (Ghostscript, default <code>"gs"</code>),
    <code>"magick"</code> (ImageMagick, default <code>"magick"</code>),
    <code>"jbig2enc"</code>, <code>"jbig2dec"</code> and
    <code>"pnmtopng"</code> (all default unset).
    @param tool tool name
    @param path path to the tool
    @throws CpdfError on error */
    public void setToolPath(String tool, String path) throws CpdfError
    {
        XsetToolPath(encodeUTF8(tool), encodeUTF8(path));
    }

    native void XloadFont(byte[] name, byte[] filename) throws CpdfError;

    /** Loads a TrueType font from the given file name, and names it. It may
    then be used when adding text or drawing, using the name in place of a
    standard font name.
    @param name name to give the font
    @param filename file name of the TrueType font
    @throws CpdfError on error */
    public void loadFont(String name, String filename) throws CpdfError
    {
        XloadFont(encodeUTF8(name), encodeUTF8(filename));
    }

    /* CHAPTER 2. Merging and Splitting */

    /** Given an array of PDFs, merges the documents into a new one, which is
    returned.
    @param pdfs array of PDF documents
    @return the merged PDF document
    @throws CpdfError on error */
    public native Pdf mergeSimple(Pdf[] pdfs) throws CpdfError;

    /** Merges the PDFs. If <code>retain_numbering</code> is true page labels
    are not rewritten. If <code>remove_duplicate_fonts</code> is true,
    duplicate fonts are merged. This is useful when the source documents for
    merging originate from the same source.
    @param pdfs array of PDF documents
    @param retain_numbering retain page numbering in output
    @param remove_duplicate_fonts remove duplicate font data by merging
    @return the merged PDF document
    @throws CpdfError on error */
    public native Pdf merge(Pdf[] pdfs, boolean retain_numbering,
                            boolean remove_duplicate_fonts)
        throws CpdfError;

    native Pdf XmergeSame(Pdf[] pdfs, boolean retain_numbering,
                          boolean remove_duplicate_fonts, byte[][] ranges)
        throws CpdfError;

    /** Merges PDFs when one or more are drawn from the same document. It has
    an additional argument - an array of page ranges, one for each PDF, e.g
    <code>{"1-3", "all"}</code>. This is used to select the pages to pick from
    each PDF. This avoids duplication of information when multiple discrete
    parts of a source PDF are included.
    @param pdfs array of PDF documents
    @param retain_numbering retain page numbering in output
    @param remove_duplicate_fonts remove duplicate font data by merging
    @param ranges array of page ranges, one for each PDF
    @return the merged PDF document
    @throws CpdfError on error */
    public Pdf mergeSame(Pdf[] pdfs, boolean retain_numbering,
                         boolean remove_duplicate_fonts, String[] ranges)
        throws CpdfError
    {
        return XmergeSame(pdfs, retain_numbering, remove_duplicate_fonts,
                          encodeUTF8s(ranges));
    }

    native Pdf XselectPages(Pdf pdf, byte[] range) throws CpdfError;

    /** Returns a new document with just those pages in the page range.
    @param pdf PDF document
    @param range page range
    @return the new PDF document
    @throws CpdfError on error */
    public Pdf selectPages(Pdf pdf, String range) throws CpdfError
    {
        return XselectPages(pdf, encodeUTF8(range));
    }

    /** Splits a document at the pages of its bookmarks at the given level (0
    = top level), returning an array of new documents. Any pages before the
    first such bookmark form a document of their own.
    @param pdf PDF document
    @param level bookmark level
    @return the new PDF documents
    @throws CpdfError on error */
    public native Pdf[] splitOnBookmarks(Pdf pdf, int level) throws CpdfError;

    /* CHAPTER 3. Pages */

    native void XscalePages(Pdf pdf, byte[] range, double sx, double sy)
        throws CpdfError;

    /** Scales the page dimensions and content by the given scale, about (0,
    0). Other boxes (crop etc. are altered as appropriate).
    @param pdf PDF document
    @param range page range
    @param sx X scale
    @param sy Y scale
    @throws CpdfError on error */
    public void scalePages(Pdf pdf, String range, double sx, double sy)
        throws CpdfError
    {
        XscalePages(pdf, encodeUTF8(range), sx, sy);
    }

    native void XscaleToFit(Pdf pdf, byte[] range, double w, double h,
                            double scale, int rotate)
        throws CpdfError;

    /** Scales the content to fit new page dimensions (width x height)
    multiplied by scale (typically 1.0). Other boxes (crop etc. are altered as
    appropriate). If <code>rotate</code> is 90 or -90, pages whose orientation
    (portrait or landscape) differs from the new page dimensions are first
    rotated by that amount, clockwise, and made upright. If
    <code>rotate</code> is 0, no pages are rotated.
    @param pdf PDF document
    @param range page range
    @param w width in points
    @param h height in points
    @param scale scale (typically 1.0)
    @param rotate rotation: 0, 90 or -90
    @throws CpdfError on error */
    public void scaleToFit(Pdf pdf, String range, double w, double h,
                           double scale, int rotate)
        throws CpdfError
    {
        XscaleToFit(pdf, encodeUTF8(range), w, h, scale, rotate);
    }

    native void XscaleToFitPaper(Pdf pdf, byte[] range, int papersize,
                                 double scale, int rotate)
        throws CpdfError;

    /** Scales the page content to fit the given page size, possibly
    multiplied by scale (typically 1.0). The rotate argument is as for {@link
    #scaleToFit(Pdf, String, double, double, double, int) scaleToFit}.
    @param pdf PDF document
    @param range page range
    @param papersize paper size, e.g {@link #a4portrait a4portrait}
    @param scale scale (typically 1.0)
    @param rotate rotation: 0, 90 or -90
    @throws CpdfError on error */
    public void scaleToFitPaper(Pdf pdf, String range, int papersize,
                                double scale, int rotate)
        throws CpdfError
    {
        XscaleToFitPaper(pdf, encodeUTF8(range), papersize, scale, rotate);
    }

    native void XscaleContents(Pdf pdf, byte[] range, int anchor, double p1,
                               double p2, double scale)
        throws CpdfError;

    /** Scales the contents of the pages in the range about the point given by
    the position, by the scale given.
    @param pdf PDF document
    @param range page range
    @param anchor anchor of position, e.g {@link #topLeft topLeft}
    @param p1 position parameter one
    @param p2 position parameter two
    @param scale scale
    @throws CpdfError on error */
    public void scaleContents(Pdf pdf, String range, int anchor, double p1,
                              double p2, double scale)
        throws CpdfError
    {
        XscaleContents(pdf, encodeUTF8(range), anchor, p1, p2, scale);
    }

    native void XshiftContents(Pdf pdf, byte[] range, double dx, double dy)
        throws CpdfError;

    /** Shifts the content of the pages in the range.
    @param pdf PDF document
    @param range page range
    @param dx x shift
    @param dy y shift
    @throws CpdfError on error */
    public void shiftContents(Pdf pdf, String range, double dx, double dy)
        throws CpdfError
    {
        XshiftContents(pdf, encodeUTF8(range), dx, dy);
    }

    native void XshiftBoxes(Pdf pdf, byte[] range, double dx, double dy)
        throws CpdfError;

    /** Shifts the boxes of the pages in the range.
    @param pdf PDF document
    @param range page range
    @param dx x shift
    @param dy y shift
    @throws CpdfError on error */
    public void shiftBoxes(Pdf pdf, String range, double dx, double dy)
        throws CpdfError
    {
        XshiftBoxes(pdf, encodeUTF8(range), dx, dy);
    }

    native void Xrotate(Pdf pdf, byte[] range, int angle) throws CpdfError;

    /** Changes the viewing rotation to an absolute value. Appropriate
    rotations are 0, 90, 180, 270.
    @param pdf PDF document
    @param range page range
    @param angle rotation
    @throws CpdfError on error */
    public void rotate(Pdf pdf, String range, int angle) throws CpdfError
    {
        Xrotate(pdf, encodeUTF8(range), angle);
    }

    native void XrotateBy(Pdf pdf, byte[] range, int angle) throws CpdfError;

    /** Changes the viewing rotation by a given number of degrees.
    Appropriate values are 90, 180, 270.
    @param pdf PDF document
    @param range page range
    @param angle rotation
    @throws CpdfError on error */
    public void rotateBy(Pdf pdf, String range, int angle) throws CpdfError
    {
        XrotateBy(pdf, encodeUTF8(range), angle);
    }

    native void XrotateContents(Pdf pdf, byte[] range, double angle)
        throws CpdfError;

    /** Rotates the content about the centre of the page by the given number
    of degrees, in a clockwise direction.
    @param pdf PDF document
    @param range page range
    @param angle angle in degrees
    @throws CpdfError on error */
    public void rotateContents(Pdf pdf, String range, double angle)
        throws CpdfError
    {
        XrotateContents(pdf, encodeUTF8(range), angle);
    }

    native void Xupright(Pdf pdf, byte[] range) throws CpdfError;

    /** Changes the viewing rotation of the pages in the range,
    counter-rotating the dimensions and content such that there is no visual
    change.
    @param pdf PDF document
    @param range page range
    @throws CpdfError on error */
    public void upright(Pdf pdf, String range) throws CpdfError
    {
        Xupright(pdf, encodeUTF8(range));
    }

    native void XhFlip(Pdf pdf, byte[] range) throws CpdfError;

    /** Flips horizontally the pages in the range.
    @param pdf PDF document
    @param range page range
    @throws CpdfError on error */
    public void hFlip(Pdf pdf, String range) throws CpdfError
    {
        XhFlip(pdf, encodeUTF8(range));
    }

    native void XvFlip(Pdf pdf, byte[] range) throws CpdfError;

    /** Flips vertically the pages in the range.
    @param pdf PDF document
    @param range page range
    @throws CpdfError on error */
    public void vFlip(Pdf pdf, String range) throws CpdfError
    {
        XvFlip(pdf, encodeUTF8(range));
    }

    native void Xcrop(Pdf pdf, byte[] range, double x, double y, double w,
                      double h)
        throws CpdfError;

    /** Crops a page, replacing any existing crop box. The dimensions are in
    points.
    @param pdf PDF document
    @param range page range
    @param x x position
    @param y y position
    @param w width
    @param h height
    @throws CpdfError on error */
    public void crop(Pdf pdf, String range, double x, double y, double w,
                     double h)
        throws CpdfError
    {
        Xcrop(pdf, encodeUTF8(range), x, y, w, h);
    }

    native void XremoveCrop(Pdf pdf, byte[] range) throws CpdfError;

    /** Removes any crop box from pages in the range.
    @param pdf PDF document
    @param range page range
    @throws CpdfError on error */
    public void removeCrop(Pdf pdf, String range) throws CpdfError
    {
        XremoveCrop(pdf, encodeUTF8(range));
    }

    native void XremoveTrim(Pdf pdf, byte[] range) throws CpdfError;

    /** Removes any trim box from pages in the range.
    @param pdf PDF document
    @param range page range
    @throws CpdfError on error */
    public void removeTrim(Pdf pdf, String range) throws CpdfError
    {
        XremoveTrim(pdf, encodeUTF8(range));
    }

    native void XremoveArt(Pdf pdf, byte[] range) throws CpdfError;

    /** Removes any art box from pages in the range.
    @param pdf PDF document
    @param range page range
    @throws CpdfError on error */
    public void removeArt(Pdf pdf, String range) throws CpdfError
    {
        XremoveArt(pdf, encodeUTF8(range));
    }

    native void XremoveBleed(Pdf pdf, byte[] range) throws CpdfError;

    /** Removes any bleed box from pages in the range.
    @param pdf PDF document
    @param range page range
    @throws CpdfError on error */
    public void removeBleed(Pdf pdf, String range) throws CpdfError
    {
        XremoveBleed(pdf, encodeUTF8(range));
    }

    native void XtrimMarks(Pdf pdf, byte[] range) throws CpdfError;

    /** Adds trim marks to the given pages, if the trimbox exists.
    @param pdf PDF document
    @param range page range
    @throws CpdfError on error */
    public void trimMarks(Pdf pdf, String range) throws CpdfError
    {
        XtrimMarks(pdf, encodeUTF8(range));
    }

    native void XshowBoxes(Pdf pdf, byte[] range) throws CpdfError;

    /** Shows the boxes on the given pages, for debug.
    @param pdf PDF document
    @param range page range
    @throws CpdfError on error */
    public void showBoxes(Pdf pdf, String range) throws CpdfError
    {
        XshowBoxes(pdf, encodeUTF8(range));
    }

    native void XhardBox(Pdf pdf, byte[] range, byte[] boxname)
        throws CpdfError;

    /** Makes a given box a 'hard box' i.e clips it explicitly.
    @param pdf PDF document
    @param range page range
    @param boxname box name, e.g <code>"/MediaBox"</code>
    @throws CpdfError on error */
    public void hardBox(Pdf pdf, String range, String boxname)
        throws CpdfError
    {
        XhardBox(pdf, encodeUTF8(range), encodeUTF8(boxname));
    }

    native void XcopyBox(Pdf pdf, byte[] range, byte[] from, byte[] to,
                         boolean mediabox_if_missing)
        throws CpdfError;

    /** Copies one box to another on the given pages, e.g. from
    <code>"/MediaBox"</code> to <code>"/CropBox"</code>. If
    <code>mediabox_if_missing</code> is true, the media box is used when the
    'from' box is missing from a page.
    @param pdf PDF document
    @param range page range
    @param from box to copy from
    @param to box to copy to
    @param mediabox_if_missing use the media box if 'from' is missing
    @throws CpdfError on error */
    public void copyBox(Pdf pdf, String range, String from, String to,
                        boolean mediabox_if_missing)
        throws CpdfError
    {
        XcopyBox(pdf, encodeUTF8(range), encodeUTF8(from), encodeUTF8(to),
                 mediabox_if_missing);
    }

    native void XcenterToFit(Pdf pdf, byte[] range, double w, double h)
        throws CpdfError;

    /** Centers the pages in the range on new pages of the given size, without
    scaling.
    @param pdf PDF document
    @param range page range
    @param w width in points
    @param h height in points
    @throws CpdfError on error */
    public void centerToFit(Pdf pdf, String range, double w, double h)
        throws CpdfError
    {
        XcenterToFit(pdf, encodeUTF8(range), w, h);
    }

    native void XcenterToFitPaper(Pdf pdf, byte[] range, int papersize)
        throws CpdfError;

    /** Centers the pages in the range on new pages of the given paper size,
    without scaling.
    @param pdf PDF document
    @param range page range
    @param papersize paper size, e.g {@link #a4portrait a4portrait}
    @throws CpdfError on error */
    public void centerToFitPaper(Pdf pdf, String range, int papersize)
        throws CpdfError
    {
        XcenterToFitPaper(pdf, encodeUTF8(range), papersize);
    }

    native void Xstretch(Pdf pdf, byte[] range, double w, double h)
        throws CpdfError;

    /** Scales pages in the range to the given size, without preserving aspect
    ratio.
    @param pdf PDF document
    @param range page range
    @param w width in points
    @param h height in points
    @throws CpdfError on error */
    public void stretch(Pdf pdf, String range, double w, double h)
        throws CpdfError
    {
        Xstretch(pdf, encodeUTF8(range), w, h);
    }

    /* CHAPTER 4. Encryption */

    /* Encryption covered under Chapter 1 in cpdflib. */

    /* CHAPTER 5. Compression */

    /** Compresses any uncompressed streams in the given PDF using the Flate
    algorithm.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void compress(Pdf pdf) throws CpdfError;

    /** Decompresses any streams in the given PDF, so long as the compression
    method is supported.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void decompress(Pdf pdf) throws CpdfError;

    /** Squeezes a pdf in memory.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void squeezeInMemory(Pdf pdf) throws CpdfError;

    /* CHAPTER 6. Bookmarks */

    /** A bookmark. */
    public static class Bookmark
    {
      /** Level, 0 being the top level */
      public int level;
      /** Target page number */
      public int page;
      /** Text */
      public String text;
      /** True if open (its children are shown) */
      public boolean open;

      /** Build a bookmark.
      @param level level, 0 being the top level
      @param page target page number
      @param text text
      @param open true if open (its children are shown) */
      public Bookmark(int level, int page, String text, boolean open)
      {
        this.level = level;
        this.page = page;
        this.text = text;
        this.open = open;
      }
    }

    native Object[] XgetBookmarks(Pdf pdf) throws CpdfError;

    /** Returns the bookmarks of a PDF, in order.
    @param pdf PDF document
    @return the bookmarks
    @throws CpdfError on error */
    public Bookmark[] getBookmarks(Pdf pdf) throws CpdfError
    {
        Object[] cols = XgetBookmarks(pdf);
        int[] levels = (int[]) cols[0];
        int[] pages = (int[]) cols[1];
        String[] texts = decodeUTF8s(cols[2]);
        int[] opens = (int[]) cols[3];
        Bookmark[] r = new Bookmark[levels.length];
        for (int x = 0; x < r.length; x++)
            r[x] = new Bookmark(levels[x], pages[x], texts[x], opens[x] != 0);
        return r;
    }

    native void XsetBookmarks(Pdf pdf, int[] levels, int[] pages,
                              byte[][] texts, boolean[] opens)
        throws CpdfError;

    /** Replaces the bookmarks of a PDF with those given.
    @param pdf PDF document
    @param marks the bookmarks
    @throws CpdfError on error */
    public void setBookmarks(Pdf pdf, Bookmark[] marks) throws CpdfError
    {
        int[] levels = new int[marks.length];
        int[] pages = new int[marks.length];
        byte[][] texts = new byte[marks.length][];
        boolean[] opens = new boolean[marks.length];
        for (int x = 0; x < marks.length; x++)
        {
            levels[x] = marks[x].level;
            pages[x] = marks[x].page;
            texts[x] = encodeUTF8(marks[x].text);
            opens[x] = marks[x].open;
        }
        XsetBookmarks(pdf, levels, pages, texts, opens);
    }

    /** Returns the bookmark data in JSON format. If
    <code>preserve_actions</code> is true, the original destinations and
    actions are preserved, rather than simplified, so that they round-trip
    through {@link #setBookmarksJSON(Pdf, byte[]) setBookmarksJSON}.
    @param pdf PDF document
    @param preserve_actions preserve actions
    @return the JSON data
    @throws CpdfError on error */
    public native byte[] getBookmarksJSON(Pdf pdf, boolean preserve_actions)
        throws CpdfError;

    /** Sets the bookmarks from JSON bookmark data.
    @param pdf PDF document
    @param data the JSON data
    @throws CpdfError on error */
    public native void setBookmarksJSON(Pdf pdf, byte[] data) throws CpdfError;

    /** Sets the bookmarks to be open down to the given level (0 = all closed,
    1 = top level open etc.), and closed below it.
    @param pdf PDF document
    @param level level
    @throws CpdfError on error */
    public native void bookmarksOpenToLevel(Pdf pdf, int level)
        throws CpdfError;

    native void XtableOfContents(Pdf pdf, byte[] font, double fontsize,
                                 byte[] title, boolean bookmark,
                                 boolean dotleader)
        throws CpdfError;

    /** Typesets a table of contents from existing bookmarks and prepends it
    to the document. If <code>bookmark</code> is set, the table of contents
    gets its own bookmark. If <code>dotleader</code> is set, entries are
    joined to their page numbers by dots.
    @param pdf PDF document
    @param font font
    @param fontsize font size
    @param title title
    @param bookmark add a bookmark for the table of contents
    @param dotleader use dot leaders
    @throws CpdfError on error */
    public void tableOfContents(Pdf pdf, String font, double fontsize,
                                String title, boolean bookmark,
                                boolean dotleader)
        throws CpdfError
    {
        XtableOfContents(pdf, encodeUTF8(font), fontsize, encodeUTF8(title),
                         bookmark, dotleader);
    }

    /* CHAPTER 7. Presentations */

    native void Xpresentation(Pdf pdf, byte[] range, byte[] transition,
                              double duration, boolean horizontal,
                              boolean inward, int direction,
                              double effect_duration)
        throws CpdfError;

    /** Adds presentation transitions to pages in the range.
    <code>transition</code> is one of <code>"Split"</code>,
    <code>"Blinds"</code>, <code>"Box"</code>, <code>"Wipe"</code>,
    <code>"Dissolve"</code>, <code>"Glitter"</code> or <code>""</code> for
    none. <code>duration</code> is the time in seconds each page is displayed,
    or negative for no automatic advance. <code>horizontal</code> and
    <code>inward</code> apply to "Split", "Blinds" and "Box".
    <code>direction</code> is in degrees (0, 90, 180, 270 or 315) for "Wipe"
    and "Glitter". <code>effect_duration</code> is the length of the
    transition itself in seconds.
    @param pdf PDF document
    @param range page range
    @param transition transition
    @param duration duration in seconds
    @param horizontal horizontal
    @param inward inward
    @param direction direction in degrees
    @param effect_duration effect duration in seconds
    @throws CpdfError on error */
    public void presentation(Pdf pdf, String range, String transition,
                             double duration, boolean horizontal,
                             boolean inward, int direction,
                             double effect_duration)
        throws CpdfError
    {
        Xpresentation(pdf, encodeUTF8(range), encodeUTF8(transition),
                      duration, horizontal, inward, direction,
                      effect_duration);
    }

    /* CHAPTER 8. Logos, Watermarks and Stamps */

    native void XstampOn(Pdf stamp_pdf, Pdf pdf, byte[] range)
        throws CpdfError;

    /** Stamps <code>stamp_pdf</code> on top of all the pages in the document
    which are in the range. The stamp is placed with its origin at the origin
    of the target document.
    @param stamp_pdf stamp
    @param pdf PDF document
    @param range page range
    @throws CpdfError on error */
    public void stampOn(Pdf stamp_pdf, Pdf pdf, String range) throws CpdfError
    {
        XstampOn(stamp_pdf, pdf, encodeUTF8(range));
    }

    native void XstampUnder(Pdf stamp_pdf, Pdf pdf, byte[] range)
        throws CpdfError;

    /** Stamps <code>stamp_pdf</code> under all the pages in the document
    which are in the range. The stamp is placed with its origin at the origin
    of the target document.
    @param stamp_pdf stamp
    @param pdf PDF document
    @param range page range
    @throws CpdfError on error */
    public void stampUnder(Pdf stamp_pdf, Pdf pdf, String range)
        throws CpdfError
    {
        XstampUnder(stamp_pdf, pdf, encodeUTF8(range));
    }

    native void XstampExtended(Pdf pdf, Pdf pdf2, byte[] range,
                               boolean isover, boolean scale_stamp_to_fit,
                               int anchor, double p1, double p2,
                               byte[] relative_to_box)
        throws CpdfError;

    /** A stamping function with extra features.
    @param pdf first PDF document
    @param pdf2 second PDF document
    @param range page range
    @param isover if true, pdf goes over pdf2, otherwise under
    @param scale_stamp_to_fit scales the stamp to fit the page
    @param anchor anchor of position to put the stamp, e.g {@link #topLeft
    topLeft}
    @param p1 position parameter one
    @param p2 position parameter two
    @param relative_to_box the box the position is relative to:
    <code>"/MediaBox"</code>, <code>"/CropBox"</code>,
    <code>"/BleedBox"</code>, <code>"/TrimBox"</code> or
    <code>"/ArtBox"</code>
    @throws CpdfError on error */
    public void stampExtended(Pdf pdf, Pdf pdf2, String range, boolean isover,
                              boolean scale_stamp_to_fit, int anchor,
                              double p1, double p2, String relative_to_box)
        throws CpdfError
    {
        XstampExtended(pdf, pdf2, encodeUTF8(range), isover,
                       scale_stamp_to_fit, anchor, p1, p2,
                       encodeUTF8(relative_to_box));
    }

    /** Combines the PDFs page-by-page, putting each page of 'over' over each
    page of 'under'. If <code>scale_to_fit</code> is true, the 'over' pages
    are scaled to fit. If <code>underneath</code> is true, 'over' is instead
    put underneath 'under'. Returns a new PDF.
    @param under PDF document
    @param over PDF document
    @param scale_to_fit scale the 'over' pages to fit
    @param underneath put 'over' underneath 'under'
    @return the new PDF document
    @throws CpdfError on error */
    public native Pdf combinePages(Pdf under, Pdf over, boolean scale_to_fit,
                                   boolean underneath)
        throws CpdfError;

    native void XaddText(boolean metrics, Pdf pdf, byte[] range, byte[] text,
                         int anchor, double p1, double p2, double linespacing,
                         int bates, int batespad, byte[] font, double fontsize,
                         double r, double g, double b, boolean underneath,
                         byte[] relative_to_box, boolean outline,
                         double opacity, int justification, boolean midline,
                         boolean topline, int rotation, boolean urlborder,
                         byte[] filename, double linewidth)
        throws CpdfError;

    /** Adds text to the pages in the given range.

    <p>The text may contain these special codes:

    <pre>
    %Page     Page number in arabic notation (1, 2, 3...)
    %roman    Page number in lower-case roman notation (i, ii, iii...)
    %Roman    Page number in upper-case roman notation (I, II, III...)
    %EndPage  Last page of document in arabic notation
    %Label    The page label of the page
    %EndLabel The page label of the last page
    %Filename The file name
    %a        Abbreviated weekday name (Sun, Mon etc.)
    %A        Full weekday name (Sunday, Monday etc.)
    %b        Abbreviated month name (Jan, Feb etc.)
    %B        Full month name (January, February etc.)
    %d        Day of the month (01-31)
    %e        Day of the month (1-31)
    %H        Hour in 24-hour clock (00-23)
    %I        Hour in 12-hour clock (01-12)
    %j        Day of the year (001-366)
    %m        Month of the year (01-12)
    %M        Minute of the hour (00-59)
    %p        "a.m" or "p.m"
    %S        Second of the minute (00-61)
    %T        Same as %H:%M:%S
    %u        Weekday (1-7, 1 = Monday)
    %w        Weekday (0-6, 0 = Monday)
    %Y        Year (0000-9999)
    %%        The % character
    </pre>

    @param metrics if true, don't actually add text but collect metrics
    @param pdf PDF document
    @param range page range
    @param text text to add
    @param anchor anchor of position, e.g {@link #topLeft topLeft}
    @param p1 position parameter one
    @param p2 position parameter two
    @param linespacing line spacing, 1.0 = normal
    @param bates starting Bates number
    @param batespad pad Bates numbers with leading zeros to this width (0 =
    none)
    @param font font
    @param fontsize font size in points
    @param r red component of colour, 0.0 - 1.0
    @param g green component of colour, 0.0 - 1.0
    @param b blue component of colour, 0.0 - 1.0
    @param underneath if true, text is added underneath rather than on top
    @param relative_to_box the box the position is relative to:
    <code>"/MediaBox"</code>, <code>"/CropBox"</code>,
    <code>"/BleedBox"</code>, <code>"/TrimBox"</code> or
    <code>"/ArtBox"</code>
    @param outline if true, text is outline rather than filled
    @param opacity opacity, 1.0 = opaque, 0.0 = wholly transparent
    @param justification justification, e.g {@link #leftJustify leftJustify}
    @param midline if true, position is relative to midline of text, not
    baseline
    @param topline if true, position is relative to topline of text, not
    baseline
    @param rotation rotation of text: 0, 90, 180 or 270
    @param urlborder if true, add a border to %URL links
    @param filename file name that this document was read from (optional)
    @param linewidth line width
    @throws CpdfError on error */
    public void addText(boolean metrics, Pdf pdf, String range, String text,
                        int anchor, double p1, double p2, double linespacing,
                        int bates, int batespad, String font, double fontsize,
                        double r, double g, double b, boolean underneath,
                        String relative_to_box, boolean outline,
                        double opacity, int justification, boolean midline,
                        boolean topline, int rotation, boolean urlborder,
                        String filename, double linewidth)
        throws CpdfError
    {
        XaddText(metrics, pdf, encodeUTF8(range), encodeUTF8(text), anchor,
                 p1, p2, linespacing, bates, batespad, encodeUTF8(font),
                 fontsize, r, g, b, underneath, encodeUTF8(relative_to_box),
                 outline, opacity, justification, midline, topline, rotation,
                 urlborder, encodeUTF8(filename), linewidth);
    }

    native void XaddRectangle(Pdf pdf, byte[] range, double w, double h,
                              int anchor, double p1, double p2, double r,
                              double g, double b, boolean outline,
                              double linewidth, double opacity,
                              byte[] relative_to_box, boolean underneath)
        throws CpdfError;

    /** Adds a rectangle of size <code>w * h</code> at the given position to
    each page in the range. Boxes are as for {@link #addText(boolean, Pdf,
    String, String, int, double, double, double, int, int, String, double,
    double, double, double, boolean, String, boolean, double, int, boolean,
    boolean, int, boolean, String, double) addText}.
    @param pdf PDF document
    @param range page range
    @param w width
    @param h height
    @param anchor anchor of position, e.g {@link #topLeft topLeft}
    @param p1 position parameter one
    @param p2 position parameter two
    @param r red component of colour, 0.0 - 1.0
    @param g green component of colour, 0.0 - 1.0
    @param b blue component of colour, 0.0 - 1.0
    @param outline if true, outline rather than fill
    @param linewidth line width
    @param opacity opacity, 1.0 = opaque, 0.0 = wholly transparent
    @param relative_to_box the box the position is relative to
    @param underneath if true, add underneath rather than on top
    @throws CpdfError on error */
    public void addRectangle(Pdf pdf, String range, double w, double h,
                             int anchor, double p1, double p2, double r,
                             double g, double b, boolean outline,
                             double linewidth, double opacity,
                             String relative_to_box, boolean underneath)
        throws CpdfError
    {
        XaddRectangle(pdf, encodeUTF8(range), w, h, anchor, p1, p2, r, g, b,
                      outline, linewidth, opacity,
                      encodeUTF8(relative_to_box), underneath);
    }

    native void XaddTextSimple(Pdf pdf, byte[] range, byte[] text, int anchor,
                               double p1, double p2, byte[] font,
                               double fontsize)
        throws CpdfError;

    /** Adds text, with most parameters default. NB %Filename cannot be used
    here.
    @param pdf PDF document
    @param range page range
    @param text text to add
    @param anchor anchor of position, e.g {@link #topLeft topLeft}
    @param p1 position parameter one
    @param p2 position parameter two
    @param font font
    @param fontsize font size in points
    @throws CpdfError on error */
    public void addTextSimple(Pdf pdf, String range, String text, int anchor,
                              double p1, double p2, String font,
                              double fontsize)
        throws CpdfError
    {
        XaddTextSimple(pdf, encodeUTF8(range), encodeUTF8(text), anchor, p1,
                       p2, encodeUTF8(font), fontsize);
    }

    native void XremoveText(Pdf pdf, byte[] range) throws CpdfError;

    /** Removes any text added by libcpdf from the given pages.
    @param pdf PDF document
    @param range page range
    @throws CpdfError on error */
    public void removeText(Pdf pdf, String range) throws CpdfError
    {
        XremoveText(pdf, encodeUTF8(range));
    }

    native int XtextWidth(byte[] font, byte[] text) throws CpdfError;

    /** Returns the width of a given string in the given standard font in
    thousandths of a point.
    @param font font
    @param text text
    @return width in thousandths of a point
    @throws CpdfError on error */
    public int textWidth(String font, String text) throws CpdfError
    {
        return XtextWidth(encodeUTF8(font), encodeUTF8(text));
    }

    native void XaddContent(byte[] content, boolean before, Pdf pdf,
                            byte[] range)
        throws CpdfError;

    /** Adds page content before (if true) or after (if false) the existing
    content to pages in the given range in the given PDF.
    @param content content to add
    @param before add before existing content
    @param pdf PDF document
    @param range page range
    @throws CpdfError on error */
    public void addContent(String content, boolean before, Pdf pdf,
                           String range)
        throws CpdfError
    {
        XaddContent(encodeUTF8(content), before, pdf, encodeUTF8(range));
    }

    native byte[] XstampAsXObject(Pdf pdf, byte[] range, Pdf stamp_pdf)
        throws CpdfError;

    /** Stamps <code>stamp_pdf</code> onto the pages in the given range in
    <code>pdf</code> as a shared Form XObject. The name of the newly-created
    XObject is returned.
    @param pdf PDF document
    @param range page range
    @param stamp_pdf stamp
    @return the name of the new XObject
    @throws CpdfError on error */
    public String stampAsXObject(Pdf pdf, String range, Pdf stamp_pdf)
        throws CpdfError
    {
        return decodeUTF8(XstampAsXObject(pdf, encodeUTF8(range), stamp_pdf));
    }

    /* CHAPTER 9. Multipage facilities */

    native void XpadBefore(Pdf pdf, byte[] range) throws CpdfError;

    /** Adds a blank page before each page in the given range.
    @param pdf PDF document
    @param range page range
    @throws CpdfError on error */
    public void padBefore(Pdf pdf, String range) throws CpdfError
    {
        XpadBefore(pdf, encodeUTF8(range));
    }

    native void XpadAfter(Pdf pdf, byte[] range) throws CpdfError;

    /** Adds a blank page after each page in the given range.
    @param pdf PDF document
    @param range page range
    @throws CpdfError on error */
    public void padAfter(Pdf pdf, String range) throws CpdfError
    {
        XpadAfter(pdf, encodeUTF8(range));
    }

    /** Adds a blank page after every n pages.
    @param pdf PDF document
    @param n number of pages
    @throws CpdfError on error */
    public native void padEvery(Pdf pdf, int n) throws CpdfError;

    /** Adds pages at the end to pad the file to a multiple of n pages in
    length.
    @param pdf PDF document
    @param n number of pages
    @throws CpdfError on error */
    public native void padMultiple(Pdf pdf, int n) throws CpdfError;

    /** Adds pages at the beginning to pad the file to a multiple of n pages in
    length.
    @param pdf PDF document
    @param n number of pages
    @throws CpdfError on error */
    public native void padMultipleBefore(Pdf pdf, int n) throws CpdfError;

    /** Imposes a PDF. There are two modes: imposing x * y, or imposing to fit
    a page of size x * y. This is controlled by <code>fit</code>.
    <code>columns</code> imposes by columns rather than rows. <code>rtl</code>
    is right-to-left, <code>btt</code> bottom-to-top. <code>center</code> is
    unused for now. <code>margin</code> is the margin around the output,
    <code>spacing</code> the spacing between imposed inputs.
    @param pdf PDF document
    @param x x parameter
    @param y y parameter
    @param fit fit to page of size x * y
    @param columns impose by columns
    @param rtl impose right-to-left
    @param btt impose bottom-to-top
    @param center unused
    @param margin margin around the output
    @param spacing spacing between imposed inputs
    @param linewidth line width
    @throws CpdfError on error */
    public native void impose(Pdf pdf, double x, double y, boolean fit,
                              boolean columns, boolean rtl, boolean btt,
                              boolean center, double margin, double spacing,
                              double linewidth)
        throws CpdfError;

    native void Xchop(Pdf pdf, byte[] range, int x, int y, boolean columns,
                      boolean rtl, boolean btt)
        throws CpdfError;

    /** Chops each page in the range into x * y pieces. If
    <code>columns</code> is set, the pieces go by columns instead of rows. If
    <code>rtl</code> is set, the pieces are taken right-to-left. If
    <code>btt</code> is set, the pieces are taken from bottom to top.
    @param pdf PDF document
    @param range page range
    @param x number of pieces horizontally
    @param y number of pieces vertically
    @param columns go by columns
    @param rtl right-to-left
    @param btt bottom-to-top
    @throws CpdfError on error */
    public void chop(Pdf pdf, String range, int x, int y, boolean columns,
                     boolean rtl, boolean btt)
        throws CpdfError
    {
        Xchop(pdf, encodeUTF8(range), x, y, columns, rtl, btt);
    }

    native void XchopH(Pdf pdf, byte[] range, boolean columns, double y)
        throws CpdfError;

    /** Chops each page in the range horizontally at position y. If
    <code>columns</code> is set, the pieces are arranged in reverse order.
    @param pdf PDF document
    @param range page range
    @param columns reverse order
    @param y position
    @throws CpdfError on error */
    public void chopH(Pdf pdf, String range, boolean columns, double y)
        throws CpdfError
    {
        XchopH(pdf, encodeUTF8(range), columns, y);
    }

    native void XchopV(Pdf pdf, byte[] range, boolean columns, double x)
        throws CpdfError;

    /** Chops each page in the range vertically at position x. If
    <code>columns</code> is set, the pieces are arranged in reverse order.
    @param pdf PDF document
    @param range page range
    @param columns reverse order
    @param x position
    @throws CpdfError on error */
    public void chopV(Pdf pdf, String range, boolean columns, double x)
        throws CpdfError
    {
        XchopV(pdf, encodeUTF8(range), columns, x);
    }

    /** Imposes a document two up by retaining the existing page size,
    scaling pages down.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void twoUp(Pdf pdf) throws CpdfError;

    /** Imposes a document two up by doubling the page size, to fit two pages
    on one.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void twoUpStack(Pdf pdf) throws CpdfError;

    /* CHAPTER 10. Annotations */

    /* Annotation subtypes, for the functions below which take them, are given
    in PDF syntax, e.g "/Link /Highlight". The first such argument selects only
    those subtypes, the second excludes those subtypes. In each case, "" means
    no filter. */

    native byte[] XannotationsJSON(Pdf pdf, byte[] range, byte[] subtypes,
                                   byte[] subtypes_no)
        throws CpdfError;

    /** Returns the annotations on pages in the range in JSON format.
    Annotation subtypes are given in PDF syntax, e.g <code>"/Link
    /Highlight"</code>. <code>subtypes</code> selects only those subtypes,
    <code>subtypes_no</code> excludes those subtypes. In each case,
    <code>""</code> means no filter.
    @param pdf PDF document
    @param range page range
    @param subtypes subtypes to include
    @param subtypes_no subtypes to exclude
    @return the JSON data
    @throws CpdfError on error */
    public byte[] annotationsJSON(Pdf pdf, String range, String subtypes,
                                  String subtypes_no)
        throws CpdfError
    {
        return XannotationsJSON(pdf, encodeUTF8(range), encodeUTF8(subtypes),
                                encodeUTF8(subtypes_no));
    }

    native void XremoveAnnotations(Pdf pdf, byte[] range, byte[] subtypes,
                                   byte[] subtypes_no)
        throws CpdfError;

    /** Removes annotations from pages in the given range. Subtypes are as for
    {@link #annotationsJSON(Pdf, String, String, String) annotationsJSON}.
    @param pdf PDF document
    @param range page range
    @param subtypes subtypes to include
    @param subtypes_no subtypes to exclude
    @throws CpdfError on error */
    public void removeAnnotations(Pdf pdf, String range, String subtypes,
                                  String subtypes_no)
        throws CpdfError
    {
        XremoveAnnotations(pdf, encodeUTF8(range), encodeUTF8(subtypes),
                           encodeUTF8(subtypes_no));
    }

    /** Adds the annotations given in JSON format to the PDF, on top of any
    existing annotations.
    @param pdf PDF document
    @param data the JSON data
    @throws CpdfError on error */
    public native void setAnnotationsJSON(Pdf pdf, byte[] data)
        throws CpdfError;

    native void XflattenAnnotations(Pdf pdf, byte[] range, byte[] subtypes,
                                    byte[] subtypes_no)
        throws CpdfError;

    /** Flattens the annotations on pages in the range, burning their
    appearances into the page content. Subtypes are as for {@link
    #annotationsJSON(Pdf, String, String, String) annotationsJSON}.
    @param pdf PDF document
    @param range page range
    @param subtypes subtypes to include
    @param subtypes_no subtypes to exclude
    @throws CpdfError on error */
    public void flattenAnnotations(Pdf pdf, String range, String subtypes,
                                   String subtypes_no)
        throws CpdfError
    {
        XflattenAnnotations(pdf, encodeUTF8(range), encodeUTF8(subtypes),
                            encodeUTF8(subtypes_no));
    }

    native void XcopyAnnotations(Pdf from, Pdf to, byte[] range)
        throws CpdfError;

    /** Copies the annotations on the given pages from one PDF to another.
    @param from PDF document to copy from
    @param to PDF document to copy to
    @param range page range
    @throws CpdfError on error */
    public void copyAnnotations(Pdf from, Pdf to, String range)
        throws CpdfError
    {
        XcopyAnnotations(from, to, encodeUTF8(range));
    }

    native void XaddRedactionAnnotation(Pdf pdf, byte[] range, double minx,
                                        double miny, double maxx, double maxy,
                                        byte[] overlay_text, byte[] font,
                                        double fontsize)
        throws CpdfError;

    /** Adds a redaction annotation covering the given rectangle to each page
    in the range. It can later be applied with {@link #redactApply(Pdf,
    String) redactApply}. <code>overlay_text</code>, if not <code>""</code>,
    is shown in the given font and size once applied.
    @param pdf PDF document
    @param range page range
    @param minx minimum x
    @param miny minimum y
    @param maxx maximum x
    @param maxy maximum y
    @param overlay_text overlay text
    @param font font
    @param fontsize font size
    @throws CpdfError on error */
    public void addRedactionAnnotation(Pdf pdf, String range, double minx,
                                       double miny, double maxx, double maxy,
                                       String overlay_text, String font,
                                       double fontsize)
        throws CpdfError
    {
        XaddRedactionAnnotation(pdf, encodeUTF8(range), minx, miny, maxx, maxy,
                                encodeUTF8(overlay_text), encodeUTF8(font),
                                fontsize);
    }

    /* CHAPTER 11. Document Information and Metadata */

    native boolean XisLinearized(byte[] filename) throws CpdfError;

    /** Finds out if a document is linearized as quickly as possible without
    loading it.
    @param filename file name
    @return true if linearized
    @throws CpdfError on error */
    public boolean isLinearized(String filename) throws CpdfError
    {
        return XisLinearized(encodeUTF8(filename));
    }

    /** Finds out if a document was written using object streams.
    @param pdf PDF document
    @return true if it has object streams
    @throws CpdfError on error */
    public native boolean hasObjectStreams(Pdf pdf) throws CpdfError;

    native byte[] Xid1(Pdf pdf) throws CpdfError;

    /** Returns the first ID string of the PDF, if any, in hexadecimal string
    format.
    @param pdf PDF document
    @return the ID string
    @throws CpdfError on error */
    public String id1(Pdf pdf) throws CpdfError
    {
        return decodeUTF8(Xid1(pdf));
    }

    native byte[] Xid2(Pdf pdf) throws CpdfError;

    /** Returns the second ID string of the PDF, if any, in hexadecimal string
    format.
    @param pdf PDF document
    @return the ID string
    @throws CpdfError on error */
    public String id2(Pdf pdf) throws CpdfError
    {
        return decodeUTF8(Xid2(pdf));
    }

    /** Returns true if the document has an AcroForm.
    @param pdf PDF document
    @return true if the document has an AcroForm
    @throws CpdfError on error */
    public native boolean hasAcroForm(Pdf pdf) throws CpdfError;

    native Object[] XgetSubformats(Pdf pdf) throws CpdfError;

    /** Returns the subformats of a PDF (if any), such as
    <code>"PDF/UA-1"</code>.
    @param pdf PDF document
    @return the subformats
    @throws CpdfError on error */
    public String[] getSubformats(Pdf pdf) throws CpdfError
    {
        return decodeUTF8s(XgetSubformats(pdf));
    }

    /** Returns the minor version number of a document.
    @param pdf PDF document
    @return the minor version number
    @throws CpdfError on error */
    public native int getVersion(Pdf pdf) throws CpdfError;

    /** Returns the major version number of a document.
    @param pdf PDF document
    @return the major version number
    @throws CpdfError on error */
    public native int getMajorVersion(Pdf pdf) throws CpdfError;

    native byte[] XgetTitle(Pdf pdf) throws CpdfError;
    native byte[] XgetAuthor(Pdf pdf) throws CpdfError;
    native byte[] XgetSubject(Pdf pdf) throws CpdfError;
    native byte[] XgetKeywords(Pdf pdf) throws CpdfError;
    native byte[] XgetCreator(Pdf pdf) throws CpdfError;
    native byte[] XgetProducer(Pdf pdf) throws CpdfError;
    native byte[] XgetCreationDate(Pdf pdf) throws CpdfError;
    native byte[] XgetModificationDate(Pdf pdf) throws CpdfError;
    native byte[] XgetTitleXMP(Pdf pdf) throws CpdfError;
    native byte[] XgetAuthorXMP(Pdf pdf) throws CpdfError;
    native byte[] XgetSubjectXMP(Pdf pdf) throws CpdfError;
    native byte[] XgetKeywordsXMP(Pdf pdf) throws CpdfError;
    native byte[] XgetCreatorXMP(Pdf pdf) throws CpdfError;
    native byte[] XgetProducerXMP(Pdf pdf) throws CpdfError;
    native byte[] XgetCreationDateXMP(Pdf pdf) throws CpdfError;
    native byte[] XgetModificationDateXMP(Pdf pdf) throws CpdfError;

    /** Returns the title of a document.
    @param pdf PDF document
    @return the title
    @throws CpdfError on error */
    public String getTitle(Pdf pdf) throws CpdfError
    {
        return decodeUTF8(XgetTitle(pdf));
    }

    /** Returns the author of a document.
    @param pdf PDF document
    @return the author
    @throws CpdfError on error */
    public String getAuthor(Pdf pdf) throws CpdfError
    {
        return decodeUTF8(XgetAuthor(pdf));
    }

    /** Returns the subject of a document.
    @param pdf PDF document
    @return the subject
    @throws CpdfError on error */
    public String getSubject(Pdf pdf) throws CpdfError
    {
        return decodeUTF8(XgetSubject(pdf));
    }

    /** Returns the keywords of a document.
    @param pdf PDF document
    @return the keywords
    @throws CpdfError on error */
    public String getKeywords(Pdf pdf) throws CpdfError
    {
        return decodeUTF8(XgetKeywords(pdf));
    }

    /** Returns the creator of a document.
    @param pdf PDF document
    @return the creator
    @throws CpdfError on error */
    public String getCreator(Pdf pdf) throws CpdfError
    {
        return decodeUTF8(XgetCreator(pdf));
    }

    /** Returns the producer of a document.
    @param pdf PDF document
    @return the producer
    @throws CpdfError on error */
    public String getProducer(Pdf pdf) throws CpdfError
    {
        return decodeUTF8(XgetProducer(pdf));
    }

    /** Returns the creation date of a document.
    @param pdf PDF document
    @return the creation date
    @throws CpdfError on error */
    public String getCreationDate(Pdf pdf) throws CpdfError
    {
        return decodeUTF8(XgetCreationDate(pdf));
    }

    /** Returns the modification date of a document.
    @param pdf PDF document
    @return the modification date
    @throws CpdfError on error */
    public String getModificationDate(Pdf pdf) throws CpdfError
    {
        return decodeUTF8(XgetModificationDate(pdf));
    }

    /** Returns the XMP title of a document.
    @param pdf PDF document
    @return the XMP title
    @throws CpdfError on error */
    public String getTitleXMP(Pdf pdf) throws CpdfError
    {
        return decodeUTF8(XgetTitleXMP(pdf));
    }

    /** Returns the XMP author of a document.
    @param pdf PDF document
    @return the XMP author
    @throws CpdfError on error */
    public String getAuthorXMP(Pdf pdf) throws CpdfError
    {
        return decodeUTF8(XgetAuthorXMP(pdf));
    }

    /** Returns the XMP subject of a document.
    @param pdf PDF document
    @return the XMP subject
    @throws CpdfError on error */
    public String getSubjectXMP(Pdf pdf) throws CpdfError
    {
        return decodeUTF8(XgetSubjectXMP(pdf));
    }

    /** Returns the XMP keywords of a document.
    @param pdf PDF document
    @return the XMP keywords
    @throws CpdfError on error */
    public String getKeywordsXMP(Pdf pdf) throws CpdfError
    {
        return decodeUTF8(XgetKeywordsXMP(pdf));
    }

    /** Returns the XMP creator of a document.
    @param pdf PDF document
    @return the XMP creator
    @throws CpdfError on error */
    public String getCreatorXMP(Pdf pdf) throws CpdfError
    {
        return decodeUTF8(XgetCreatorXMP(pdf));
    }

    /** Returns the XMP producer of a document.
    @param pdf PDF document
    @return the XMP producer
    @throws CpdfError on error */
    public String getProducerXMP(Pdf pdf) throws CpdfError
    {
        return decodeUTF8(XgetProducerXMP(pdf));
    }

    /** Returns the XMP creation date of a document.
    @param pdf PDF document
    @return the XMP creation date
    @throws CpdfError on error */
    public String getCreationDateXMP(Pdf pdf) throws CpdfError
    {
        return decodeUTF8(XgetCreationDateXMP(pdf));
    }

    /** Returns the XMP modification date of a document.
    @param pdf PDF document
    @return the XMP modification date
    @throws CpdfError on error */
    public String getModificationDateXMP(Pdf pdf) throws CpdfError
    {
        return decodeUTF8(XgetModificationDateXMP(pdf));
    }

    native void XsetTitle(Pdf pdf, byte[] str) throws CpdfError;
    native void XsetAuthor(Pdf pdf, byte[] str) throws CpdfError;
    native void XsetSubject(Pdf pdf, byte[] str) throws CpdfError;
    native void XsetKeywords(Pdf pdf, byte[] str) throws CpdfError;
    native void XsetCreator(Pdf pdf, byte[] str) throws CpdfError;
    native void XsetProducer(Pdf pdf, byte[] str) throws CpdfError;
    native void XsetCreationDate(Pdf pdf, byte[] str) throws CpdfError;
    native void XsetModificationDate(Pdf pdf, byte[] str) throws CpdfError;
    native void XsetTitleXMP(Pdf pdf, byte[] str) throws CpdfError;
    native void XsetAuthorXMP(Pdf pdf, byte[] str) throws CpdfError;
    native void XsetSubjectXMP(Pdf pdf, byte[] str) throws CpdfError;
    native void XsetKeywordsXMP(Pdf pdf, byte[] str) throws CpdfError;
    native void XsetCreatorXMP(Pdf pdf, byte[] str) throws CpdfError;
    native void XsetProducerXMP(Pdf pdf, byte[] str) throws CpdfError;
    native void XsetCreationDateXMP(Pdf pdf, byte[] str) throws CpdfError;
    native void XsetModificationDateXMP(Pdf pdf, byte[] str) throws CpdfError;

    /** Sets the title of a document.
    @param pdf PDF document
    @param str the title
    @throws CpdfError on error */
    public void setTitle(Pdf pdf, String str) throws CpdfError
    {
        XsetTitle(pdf, encodeUTF8(str));
    }

    /** Sets the author of a document.
    @param pdf PDF document
    @param str the author
    @throws CpdfError on error */
    public void setAuthor(Pdf pdf, String str) throws CpdfError
    {
        XsetAuthor(pdf, encodeUTF8(str));
    }

    /** Sets the subject of a document.
    @param pdf PDF document
    @param str the subject
    @throws CpdfError on error */
    public void setSubject(Pdf pdf, String str) throws CpdfError
    {
        XsetSubject(pdf, encodeUTF8(str));
    }

    /** Sets the keywords of a document.
    @param pdf PDF document
    @param str the keywords
    @throws CpdfError on error */
    public void setKeywords(Pdf pdf, String str) throws CpdfError
    {
        XsetKeywords(pdf, encodeUTF8(str));
    }

    /** Sets the creator of a document.
    @param pdf PDF document
    @param str the creator
    @throws CpdfError on error */
    public void setCreator(Pdf pdf, String str) throws CpdfError
    {
        XsetCreator(pdf, encodeUTF8(str));
    }

    /** Sets the producer of a document.
    @param pdf PDF document
    @param str the producer
    @throws CpdfError on error */
    public void setProducer(Pdf pdf, String str) throws CpdfError
    {
        XsetProducer(pdf, encodeUTF8(str));
    }

    /** Sets the creation date of a document. The date <code>"now"</code>
    means now.
    @param pdf PDF document
    @param str the creation date
    @throws CpdfError on error */
    public void setCreationDate(Pdf pdf, String str) throws CpdfError
    {
        XsetCreationDate(pdf, encodeUTF8(str));
    }

    /** Sets the modification date of a document. The date <code>"now"</code>
    means now.
    @param pdf PDF document
    @param str the modification date
    @throws CpdfError on error */
    public void setModificationDate(Pdf pdf, String str) throws CpdfError
    {
        XsetModificationDate(pdf, encodeUTF8(str));
    }

    /** Sets the XMP title of a document.
    @param pdf PDF document
    @param str the title
    @throws CpdfError on error */
    public void setTitleXMP(Pdf pdf, String str) throws CpdfError
    {
        XsetTitleXMP(pdf, encodeUTF8(str));
    }

    /** Sets the XMP author of a document.
    @param pdf PDF document
    @param str the author
    @throws CpdfError on error */
    public void setAuthorXMP(Pdf pdf, String str) throws CpdfError
    {
        XsetAuthorXMP(pdf, encodeUTF8(str));
    }

    /** Sets the XMP subject of a document.
    @param pdf PDF document
    @param str the subject
    @throws CpdfError on error */
    public void setSubjectXMP(Pdf pdf, String str) throws CpdfError
    {
        XsetSubjectXMP(pdf, encodeUTF8(str));
    }

    /** Sets the XMP keywords of a document.
    @param pdf PDF document
    @param str the keywords
    @throws CpdfError on error */
    public void setKeywordsXMP(Pdf pdf, String str) throws CpdfError
    {
        XsetKeywordsXMP(pdf, encodeUTF8(str));
    }

    /** Sets the XMP creator of a document.
    @param pdf PDF document
    @param str the creator
    @throws CpdfError on error */
    public void setCreatorXMP(Pdf pdf, String str) throws CpdfError
    {
        XsetCreatorXMP(pdf, encodeUTF8(str));
    }

    /** Sets the XMP producer of a document.
    @param pdf PDF document
    @param str the producer
    @throws CpdfError on error */
    public void setProducerXMP(Pdf pdf, String str) throws CpdfError
    {
        XsetProducerXMP(pdf, encodeUTF8(str));
    }

    /** Sets the XMP creation date of a document. The date <code>"now"</code>
    means now.
    @param pdf PDF document
    @param str the creation date
    @throws CpdfError on error */
    public void setCreationDateXMP(Pdf pdf, String str) throws CpdfError
    {
        XsetCreationDateXMP(pdf, encodeUTF8(str));
    }

    /** Sets the XMP modification date of a document. The date
    <code>"now"</code> means now.
    @param pdf PDF document
    @param str the modification date
    @throws CpdfError on error */
    public void setModificationDateXMP(Pdf pdf, String str) throws CpdfError
    {
        XsetModificationDateXMP(pdf, encodeUTF8(str));
    }

    native int[] XgetDateComponents(byte[] datestring) throws CpdfError;

    /** Returns the components from a PDF date string. They are, in order:
    year, month (1-12), day (1-31), hours (0-23), minutes (0-59), seconds
    (0-59), hour offset from UT (-23 to 23), and minute offset from UT (-59 to
    59).
    @param datestring the date string
    @param r array of length 8 to receive the components
    @throws CpdfError on error */
    public void getDateComponents(String datestring, int[] r)
        throws CpdfError
    {
        int[] c = XgetDateComponents(encodeUTF8(datestring));
        System.arraycopy(c, 0, r, 0, 8);
    }

    native byte[] XdateStringOfComponents(int year, int month, int day,
                                          int hour, int minute, int second,
                                          int hour_offset, int minute_offset)
        throws CpdfError;

    /** Builds a PDF date string from individual components.
    @param year year
    @param month month (1-12)
    @param day day (1-31)
    @param hour hour (0-23)
    @param minute minute (0-59)
    @param second second (0-59)
    @param hour_offset hour offset from UT (-23 to 23)
    @param minute_offset minute offset from UT (-59 to 59)
    @return the date string
    @throws CpdfError on error */
    public String dateStringOfComponents(int year, int month, int day,
                                         int hour, int minute, int second,
                                         int hour_offset, int minute_offset)
        throws CpdfError
    {
        return decodeUTF8(XdateStringOfComponents(year, month, day, hour,
                                                  minute, second, hour_offset,
                                                  minute_offset));
    }

    /** Gets the viewing rotation for a given page.
    @param pdf PDF document
    @param pagenumber page number
    @return the rotation
    @throws CpdfError on error */
    public native int getPageRotation(Pdf pdf, int pagenumber)
        throws CpdfError;

    native boolean XhasBox(Pdf pdf, int pagenumber, byte[] boxname)
        throws CpdfError;

    /** Returns true if that page has the given box, e.g
    <code>"/CropBox"</code>.
    @param pdf PDF document
    @param pagenumber page number
    @param boxname box name
    @return true if the page has the box
    @throws CpdfError on error */
    public boolean hasBox(Pdf pdf, int pagenumber, String boxname)
        throws CpdfError
    {
        return XhasBox(pdf, pagenumber, encodeUTF8(boxname));
    }

    /** Returns the number of annotations on a given page.
    @param pdf PDF document
    @param pagenumber page number
    @return the number of annotations
    @throws CpdfError on error */
    public native int numAnnots(Pdf pdf, int pagenumber) throws CpdfError;

    /** Gets the media box of a page, filling in min x, max x, min y, max y in
    points.
    @param pdf PDF document
    @param pagenumber page number
    @param r array of length 4 to receive the box
    @throws CpdfError on error */
    public native void getMediaBox(Pdf pdf, int pagenumber, double[] r)
        throws CpdfError;

    /** Gets the crop box of a page, filling in min x, max x, min y, max y in
    points. Only succeeds if such a box exists, as checked by {@link
    #hasBox(Pdf, int, String) hasBox}.
    @param pdf PDF document
    @param pagenumber page number
    @param r array of length 4 to receive the box
    @throws CpdfError on error */
    public native void getCropBox(Pdf pdf, int pagenumber, double[] r)
        throws CpdfError;

    /** Gets the bleed box of a page, filling in min x, max x, min y, max y in
    points. Only succeeds if such a box exists, as checked by {@link
    #hasBox(Pdf, int, String) hasBox}.
    @param pdf PDF document
    @param pagenumber page number
    @param r array of length 4 to receive the box
    @throws CpdfError on error */
    public native void getBleedBox(Pdf pdf, int pagenumber, double[] r)
        throws CpdfError;

    /** Gets the art box of a page, filling in min x, max x, min y, max y in
    points. Only succeeds if such a box exists, as checked by {@link
    #hasBox(Pdf, int, String) hasBox}.
    @param pdf PDF document
    @param pagenumber page number
    @param r array of length 4 to receive the box
    @throws CpdfError on error */
    public native void getArtBox(Pdf pdf, int pagenumber, double[] r)
        throws CpdfError;

    /** Gets the trim box of a page, filling in min x, max x, min y, max y in
    points. Only succeeds if such a box exists, as checked by {@link
    #hasBox(Pdf, int, String) hasBox}.
    @param pdf PDF document
    @param pagenumber page number
    @param r array of length 4 to receive the box
    @throws CpdfError on error */
    public native void getTrimBox(Pdf pdf, int pagenumber, double[] r)
        throws CpdfError;

    native void XsetMediabox(Pdf pdf, byte[] range, double minx, double maxx,
                             double miny, double maxy)
        throws CpdfError;
    native void XsetCropBox(Pdf pdf, byte[] range, double minx, double maxx,
                            double miny, double maxy)
        throws CpdfError;
    native void XsetTrimBox(Pdf pdf, byte[] range, double minx, double maxx,
                            double miny, double maxy)
        throws CpdfError;
    native void XsetArtBox(Pdf pdf, byte[] range, double minx, double maxx,
                           double miny, double maxy)
        throws CpdfError;
    native void XsetBleedBox(Pdf pdf, byte[] range, double minx, double maxx,
                             double miny, double maxy)
        throws CpdfError;

    /** Sets the media box of the pages in the range.
    @param pdf PDF document
    @param range page range
    @param minx min x
    @param maxx max x
    @param miny min y
    @param maxy max y
    @throws CpdfError on error */
    public void setMediabox(Pdf pdf, String range, double minx, double maxx,
                            double miny, double maxy)
        throws CpdfError
    {
        XsetMediabox(pdf, encodeUTF8(range), minx, maxx, miny, maxy);
    }

    /** Sets the crop box of the pages in the range.
    @param pdf PDF document
    @param range page range
    @param minx min x
    @param maxx max x
    @param miny min y
    @param maxy max y
    @throws CpdfError on error */
    public void setCropBox(Pdf pdf, String range, double minx, double maxx,
                           double miny, double maxy)
        throws CpdfError
    {
        XsetCropBox(pdf, encodeUTF8(range), minx, maxx, miny, maxy);
    }

    /** Sets the trim box of the pages in the range.
    @param pdf PDF document
    @param range page range
    @param minx min x
    @param maxx max x
    @param miny min y
    @param maxy max y
    @throws CpdfError on error */
    public void setTrimBox(Pdf pdf, String range, double minx, double maxx,
                           double miny, double maxy)
        throws CpdfError
    {
        XsetTrimBox(pdf, encodeUTF8(range), minx, maxx, miny, maxy);
    }

    /** Sets the art box of the pages in the range.
    @param pdf PDF document
    @param range page range
    @param minx min x
    @param maxx max x
    @param miny min y
    @param maxy max y
    @throws CpdfError on error */
    public void setArtBox(Pdf pdf, String range, double minx, double maxx,
                          double miny, double maxy)
        throws CpdfError
    {
        XsetArtBox(pdf, encodeUTF8(range), minx, maxx, miny, maxy);
    }

    /** Sets the bleed box of the pages in the range.
    @param pdf PDF document
    @param range page range
    @param minx min x
    @param maxx max x
    @param miny min y
    @param maxy max y
    @throws CpdfError on error */
    public void setBleedBox(Pdf pdf, String range, double minx, double maxx,
                            double miny, double maxy)
        throws CpdfError
    {
        XsetBleedBox(pdf, encodeUTF8(range), minx, maxx, miny, maxy);
    }

    /** Returns JSON data for the page information.
    @param pdf PDF document
    @return the JSON data
    @throws CpdfError on error */
    public native byte[] pageInfoJSON(Pdf pdf) throws CpdfError;

    /** Marks a document as trapped.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void markTrapped(Pdf pdf) throws CpdfError;

    /** Marks a document as untrapped.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void markUntrapped(Pdf pdf) throws CpdfError;

    /** Marks a document as trapped in XMP metadata.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void markTrappedXMP(Pdf pdf) throws CpdfError;

    /** Marks a document as untrapped in XMP metadata.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void markUntrappedXMP(Pdf pdf) throws CpdfError;

    /** Sets the page layout for a document.
    @param pdf PDF document
    @param layout layout, e.g {@link #singlePage singlePage}
    @throws CpdfError on error */
    public native void setPageLayout(Pdf pdf, int layout) throws CpdfError;

    /** Returns the page layout for a document.
    @param pdf PDF document
    @return layout, e.g {@link #singlePage singlePage}
    @throws CpdfError on error */
    public native int getPageLayout(Pdf pdf) throws CpdfError;

    /** Sets the page mode for a document.
    @param pdf PDF document
    @param mode page mode, e.g {@link #useNone useNone}
    @throws CpdfError on error */
    public native void setPageMode(Pdf pdf, int mode) throws CpdfError;

    /** Returns the page mode for a document.
    @param pdf PDF document
    @return page mode, e.g {@link #useNone useNone}
    @throws CpdfError on error */
    public native int getPageMode(Pdf pdf) throws CpdfError;

    /** Sets the hide toolbar flag.
    @param pdf PDF document
    @param flag flag
    @throws CpdfError on error */
    public native void hideToolbar(Pdf pdf, boolean flag) throws CpdfError;

    /** Gets the hide toolbar flag.
    @param pdf PDF document
    @return flag
    @throws CpdfError on error */
    public native boolean getHideToolbar(Pdf pdf) throws CpdfError;

    /** Sets the hide menu bar flag.
    @param pdf PDF document
    @param flag flag
    @throws CpdfError on error */
    public native void hideMenubar(Pdf pdf, boolean flag) throws CpdfError;

    /** Gets the hide menu bar flag.
    @param pdf PDF document
    @return flag
    @throws CpdfError on error */
    public native boolean getHideMenubar(Pdf pdf) throws CpdfError;

    /** Sets the hide window UI flag.
    @param pdf PDF document
    @param flag flag
    @throws CpdfError on error */
    public native void hideWindowUi(Pdf pdf, boolean flag) throws CpdfError;

    /** Gets the hide window UI flag.
    @param pdf PDF document
    @return flag
    @throws CpdfError on error */
    public native boolean getHideWindowUi(Pdf pdf) throws CpdfError;

    /** Sets the fit window flag.
    @param pdf PDF document
    @param flag flag
    @throws CpdfError on error */
    public native void fitWindow(Pdf pdf, boolean flag) throws CpdfError;

    /** Gets the fit window flag.
    @param pdf PDF document
    @return flag
    @throws CpdfError on error */
    public native boolean getFitWindow(Pdf pdf) throws CpdfError;

    /** Sets the center window flag.
    @param pdf PDF document
    @param flag flag
    @throws CpdfError on error */
    public native void centerWindow(Pdf pdf, boolean flag) throws CpdfError;

    /** Gets the center window flag.
    @param pdf PDF document
    @return flag
    @throws CpdfError on error */
    public native boolean getCenterWindow(Pdf pdf) throws CpdfError;

    /** Sets the display document title flag.
    @param pdf PDF document
    @param flag flag
    @throws CpdfError on error */
    public native void displayDocTitle(Pdf pdf, boolean flag) throws CpdfError;

    /** Gets the display document title flag.
    @param pdf PDF document
    @return flag
    @throws CpdfError on error */
    public native boolean getDisplayDocTitle(Pdf pdf) throws CpdfError;

    /** Sets the non full screen page mode.
    @param pdf PDF document
    @param mode page mode, e.g {@link #useNone useNone}
    @throws CpdfError on error */
    public native void nonFullScreenPageMode(Pdf pdf, int mode)
        throws CpdfError;

    /** Gets the non full screen page mode.
    @param pdf PDF document
    @return page mode, e.g {@link #useNone useNone}
    @throws CpdfError on error */
    public native int getNonFullScreenPageMode(Pdf pdf) throws CpdfError;

    /** Sets the PDF to open, possibly with zoom-to-fit, at the given page
    number.
    @param pdf PDF document
    @param fit zoom to fit
    @param pagenumber page number
    @throws CpdfError on error */
    public native void openAtPage(Pdf pdf, boolean fit, int pagenumber)
        throws CpdfError;

    native void XopenAtPageCustom(Pdf pdf, byte[] destination)
        throws CpdfError;

    /** Sets the PDF to open at the destination described by the string, e.g
    <code>"[4 /FitR 100 100 300 300]"</code>.
    @param pdf PDF document
    @param destination destination
    @throws CpdfError on error */
    public void openAtPageCustom(Pdf pdf, String destination)
        throws CpdfError
    {
        XopenAtPageCustom(pdf, encodeUTF8(destination));
    }

    native void XsetMetadataFromFile(Pdf pdf, byte[] filename)
        throws CpdfError;

    /** Sets the XMP metadata of a document, given a file name.
    @param pdf PDF document
    @param filename file name
    @throws CpdfError on error */
    public void setMetadataFromFile(Pdf pdf, String filename) throws CpdfError
    {
        XsetMetadataFromFile(pdf, encodeUTF8(filename));
    }

    /** Sets the XMP metadata from an array of bytes.
    @param pdf PDF document
    @param data the metadata
    @throws CpdfError on error */
    public native void setMetadataFromByteArray(Pdf pdf, byte[] data)
        throws CpdfError;

    /** Returns the XMP metadata.
    @param pdf PDF document
    @return the metadata
    @throws CpdfError on error */
    public native byte[] getMetadata(Pdf pdf) throws CpdfError;

    /** Removes the XMP metadata from a document.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void removeMetadata(Pdf pdf) throws CpdfError;

    /** Builds fresh metadata as best it can from existing metadata in the
    document.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void createMetadata(Pdf pdf) throws CpdfError;

    native void XsetMetadataDate(Pdf pdf, byte[] date) throws CpdfError;

    /** Sets the metadata date for a PDF. The date is given in PDF date format
    -- cpdf will convert it to XMP format. The date <code>"now"</code> means
    now.
    @param pdf PDF document
    @param date date
    @throws CpdfError on error */
    public void setMetadataDate(Pdf pdf, String date) throws CpdfError
    {
        XsetMetadataDate(pdf, encodeUTF8(date));
    }

    native void XaddPageLabels(Pdf pdf, int style, byte[] prefix, int offset,
                               byte[] range, boolean progress)
        throws CpdfError;

    /** Adds page labels. The prefix is prefix text for each label. The range
    is the page range the labels apply to. Offset can be used to shift the
    numbering up or down.
    @param pdf PDF document
    @param style page label style, e.g {@link #decimalArabic decimalArabic}
    @param prefix prefix text for each label
    @param offset offset
    @param range page range
    @param progress progress
    @throws CpdfError on error */
    public void addPageLabels(Pdf pdf, int style, String prefix, int offset,
                              String range, boolean progress)
        throws CpdfError
    {
        XaddPageLabels(pdf, style, encodeUTF8(prefix), offset,
                       encodeUTF8(range), progress);
    }

    /** Removes the page labels from the document.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void removePageLabels(Pdf pdf) throws CpdfError;

    native byte[] XgetPageLabelStringForPage(Pdf pdf, int pagenumber)
        throws CpdfError;

    /** Calculates the full label string for a given page, and returns it.
    @param pdf PDF document
    @param pagenumber page number
    @return the label string
    @throws CpdfError on error */
    public String getPageLabelStringForPage(Pdf pdf, int pagenumber)
        throws CpdfError
    {
        return decodeUTF8(XgetPageLabelStringForPage(pdf, pagenumber));
    }

    /** A page label definition. It applies from <code>startpage</code> until
    the start page of the next definition, or the end of the document.

    <p>For example, a document might have five pages of introduction with
    roman numerals, followed by the rest of the pages in decimal arabic,
    numbered from one:

    <pre>
    style = lowercaseRoman, prefix = "", startpage = 1, startvalue = 1
    style = decimalArabic, prefix = "", startpage = 6, startvalue = 1
    </pre> */
    public static class PageLabel
    {
      /** Style of numbering, e.g {@link #decimalArabic decimalArabic} */
      public int style;
      /** Prefix text for each label */
      public String prefix;
      /** First page to which it applies */
      public int startpage;
      /** Number given to that first page */
      public int startvalue;

      /** Build a page label definition.
      @param style style of numbering, e.g {@link #decimalArabic
      decimalArabic}
      @param prefix prefix text for each label
      @param startpage first page to which it applies
      @param startvalue number given to that first page */
      public PageLabel(int style, String prefix, int startpage, int startvalue)
      {
        this.style = style;
        this.prefix = prefix;
        this.startpage = startpage;
        this.startvalue = startvalue;
      }
    }

    native Object[] XgetPageLabels(Pdf pdf) throws CpdfError;

    /** Returns the page label definitions of a PDF.
    @param pdf PDF document
    @return the page label definitions
    @throws CpdfError on error */
    public PageLabel[] getPageLabels(Pdf pdf) throws CpdfError
    {
        Object[] cols = XgetPageLabels(pdf);
        int[] styles = (int[]) cols[0];
        String[] prefixes = decodeUTF8s(cols[1]);
        int[] startpages = (int[]) cols[2];
        int[] startvalues = (int[]) cols[3];
        PageLabel[] r = new PageLabel[styles.length];
        for (int x = 0; x < r.length; x++)
            r[x] = new PageLabel(styles[x], prefixes[x], startpages[x],
                                 startvalues[x]);
        return r;
    }

    /** Returns the composition data in JSON format.
    @param filesize the file size in bytes
    @param pdf PDF document
    @return the JSON data
    @throws CpdfError on error */
    public native byte[] compositionJSON(int filesize, Pdf pdf)
        throws CpdfError;

    native void XsetLanguage(Pdf pdf, byte[] language) throws CpdfError;

    /** Sets the document's language, for example <code>"en-US"</code>.
    @param pdf PDF document
    @param language language
    @throws CpdfError on error */
    public void setLanguage(Pdf pdf, String language) throws CpdfError
    {
        XsetLanguage(pdf, encodeUTF8(language));
    }

    native byte[] XgetLanguage(Pdf pdf) throws CpdfError;

    /** Returns the document's language, or <code>""</code> if not set.
    @param pdf PDF document
    @return the language
    @throws CpdfError on error */
    public String getLanguage(Pdf pdf) throws CpdfError
    {
        return decodeUTF8(XgetLanguage(pdf));
    }

    /** Removes all metadata streams from the document, not just the
    document-level one.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void removeAllMetadata(Pdf pdf) throws CpdfError;

    /** Adds page labels given in the JSON format used by <code>cpdf
    -print-page-labels-json</code>.
    @param pdf PDF document
    @param data the JSON data
    @throws CpdfError on error */
    public native void addPageLabelsJSON(Pdf pdf, byte[] data)
        throws CpdfError;

    /** Returns basic information about any digital signatures in the document
    as a JSON array.
    @param pdf PDF document
    @return the JSON data
    @throws CpdfError on error */
    public native byte[] signatureInfoJSON(Pdf pdf) throws CpdfError;

    /* CHAPTER 12. File Attachments */

    native void XattachFile(byte[] filename, Pdf pdf) throws CpdfError;
    native void XattachFileToPage(byte[] filename, Pdf pdf, int pagenumber)
        throws CpdfError;
    native void XattachFileFromMemory(byte[] data, byte[] filename, Pdf pdf)
        throws CpdfError;
    native void XattachFileToPageFromMemory(byte[] data, byte[] filename,
                                            Pdf pdf, int pagenumber)
        throws CpdfError;

    /** Attaches a file to the pdf. It is attached at document level.
    @param filename file name
    @param pdf PDF document
    @throws CpdfError on error */
    public void attachFile(String filename, Pdf pdf) throws CpdfError
    {
        XattachFile(encodeUTF8(filename), pdf);
    }

    /** Attaches a file, given its file name, pdf, and the page number to
    which it should be attached.
    @param filename file name
    @param pdf PDF document
    @param pagenumber page number
    @throws CpdfError on error */
    public void attachFileToPage(String filename, Pdf pdf, int pagenumber)
        throws CpdfError
    {
        XattachFileToPage(encodeUTF8(filename), pdf, pagenumber);
    }

    /** Attaches data from memory, just like {@link #attachFile(String, Pdf)
    attachFile}.
    @param data the data
    @param filename file name to give the attachment
    @param pdf PDF document
    @throws CpdfError on error */
    public void attachFileFromMemory(byte[] data, String filename, Pdf pdf)
        throws CpdfError
    {
        XattachFileFromMemory(data, encodeUTF8(filename), pdf);
    }

    /** Attaches data from memory, just like {@link #attachFileToPage(String,
    Pdf, int) attachFileToPage}.
    @param data the data
    @param filename file name to give the attachment
    @param pdf PDF document
    @param pagenumber page number
    @throws CpdfError on error */
    public void attachFileToPageFromMemory(byte[] data, String filename,
                                           Pdf pdf, int pagenumber)
        throws CpdfError
    {
        XattachFileToPageFromMemory(data, encodeUTF8(filename), pdf,
                                    pagenumber);
    }

    /** Removes all page- and document-level attachments from a document.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void removeAttachedFiles(Pdf pdf) throws CpdfError;

    /** An attachment. */
    public static class Attachment
    {
      /** File name */
      public String name;
      /** Page number, or 0 if attached to the document */
      public int page;
      /** Description, or "" if none */
      public String description;
      /** Associated file relationship e.g "Source", or "" */
      public String relationship;
      /** The file's contents */
      public byte[] data;

      /** Build an attachment.
      @param name file name
      @param page page number, or 0 if attached to the document
      @param description description, or "" if none
      @param relationship associated file relationship e.g "Source", or ""
      @param data the file's contents */
      public Attachment(String name, int page, String description,
                        String relationship, byte[] data)
      {
        this.name = name;
        this.page = page;
        this.description = description;
        this.relationship = relationship;
        this.data = data;
      }
    }

    native Object[] XgetAttachments(Pdf pdf) throws CpdfError;

    /** Returns the page- and document-level attachments of a PDF, including
    their data.
    @param pdf PDF document
    @return the attachments
    @throws CpdfError on error */
    public Attachment[] getAttachments(Pdf pdf) throws CpdfError
    {
        Object[] cols = XgetAttachments(pdf);
        String[] names = decodeUTF8s(cols[0]);
        int[] pages = (int[]) cols[1];
        String[] descriptions = decodeUTF8s(cols[2]);
        String[] relationships = decodeUTF8s(cols[3]);
        Object[] datas = (Object[]) cols[4];
        Attachment[] r = new Attachment[names.length];
        for (int x = 0; x < r.length; x++)
            r[x] = new Attachment(names[x], pages[x], descriptions[x],
                                  relationships[x], (byte[]) datas[x]);
        return r;
    }

    native void XattachFileExtended(byte[] filename, Pdf pdf, int pagenumber,
                                    byte[] relationship, byte[] description)
        throws CpdfError;

    /** Attaches a file, with an optional associated file relationship and
    description (<code>""</code> for none). If <code>pagenumber</code> is
    zero, it is attached to the document, otherwise to the given page.
    @param filename file name
    @param pdf PDF document
    @param pagenumber page number, or 0 for the document
    @param relationship associated file relationship, e.g
    <code>"Source"</code>
    @param description description
    @throws CpdfError on error */
    public void attachFileExtended(String filename, Pdf pdf, int pagenumber,
                                   String relationship, String description)
        throws CpdfError
    {
        XattachFileExtended(encodeUTF8(filename), pdf, pagenumber,
                            encodeUTF8(relationship), encodeUTF8(description));
    }

    /** Returns the attachments of a PDF as JSON, in the format of <code>cpdf
    -list-attached-files -json</code>, including their data if
    <code>include_data</code> is true.
    @param pdf PDF document
    @param include_data include the data
    @return the JSON data
    @throws CpdfError on error */
    public native byte[] attachmentsJSON(Pdf pdf, boolean include_data)
        throws CpdfError;

    /** Adds attachments from JSON in the format returned by {@link
    #attachmentsJSON(Pdf, boolean) attachmentsJSON} with
    <code>include_data</code> true. "Name" and "Data" are required; "Page" (0
    or absent = document-level), "Description" and "Relationship" are
    optional.
    @param pdf PDF document
    @param data the JSON data
    @throws CpdfError on error */
    public native void addAttachmentsJSON(Pdf pdf, byte[] data)
        throws CpdfError;

    /* CHAPTER 13. Images */

    /** An image. */
    public static class Image
    {
      /** Object number, or 0 for an inline image */
      public int objnum;
      /** Pages on which it is used, as a page range */
      public String pages;
      /** Name */
      public String name;
      /** Width in pixels */
      public int width;
      /** Height in pixels */
      public int height;
      /** Size of the image data in bytes */
      public int size;
      /** Bits per component */
      public int bpc;
      /** Colour space */
      public String colspace;
      /** Compression filter */
      public String filter;

      /** Build an image.
      @param objnum object number, or 0 for an inline image
      @param pages pages on which it is used, as a page range
      @param name name
      @param width width in pixels
      @param height height in pixels
      @param size size of the image data in bytes
      @param bpc bits per component
      @param colspace colour space
      @param filter compression filter */
      public Image(int objnum, String pages, String name, int width,
                   int height, int size, int bpc, String colspace,
                   String filter)
      {
        this.objnum = objnum;
        this.pages = pages;
        this.name = name;
        this.width = width;
        this.height = height;
        this.size = size;
        this.bpc = bpc;
        this.colspace = colspace;
        this.filter = filter;
      }
    }

    native Object[] XgetImages(Pdf pdf, boolean inline) throws CpdfError;

    /** Returns the images in a PDF, including inline images if
    <code>inline</code> is true.
    @param pdf PDF document
    @param inline include inline images
    @return the images
    @throws CpdfError on error */
    public Image[] getImages(Pdf pdf, boolean inline) throws CpdfError
    {
        Object[] cols = XgetImages(pdf, inline);
        int[] objnums = (int[]) cols[0];
        String[] pages = decodeUTF8s(cols[1]);
        String[] names = decodeUTF8s(cols[2]);
        int[] widths = (int[]) cols[3];
        int[] heights = (int[]) cols[4];
        int[] sizes = (int[]) cols[5];
        int[] bpcs = (int[]) cols[6];
        String[] colspaces = decodeUTF8s(cols[7]);
        String[] filters = decodeUTF8s(cols[8]);
        Image[] r = new Image[objnums.length];
        for (int x = 0; x < r.length; x++)
            r[x] = new Image(objnums[x], pages[x], names[x], widths[x],
                             heights[x], sizes[x], bpcs[x], colspaces[x],
                             filters[x]);
        return r;
    }

    /** A use of an image on a page, and its resolution there. */
    public static class ImageResolution
    {
      /** Page number */
      public int page;
      /** Image name */
      public String name;
      /** Width in pixels */
      public int xpixels;
      /** Height in pixels */
      public int ypixels;
      /** Horizontal resolution in dpi */
      public double xres;
      /** Vertical resolution in dpi */
      public double yres;
      /** Object number, or 0 for an inline image */
      public int objnum;

      /** Build an image resolution.
      @param page page number
      @param name image name
      @param xpixels width in pixels
      @param ypixels height in pixels
      @param xres horizontal resolution in dpi
      @param yres vertical resolution in dpi
      @param objnum object number, or 0 for an inline image */
      public ImageResolution(int page, String name, int xpixels, int ypixels,
                             double xres, double yres, int objnum)
      {
        this.page = page;
        this.name = name;
        this.xpixels = xpixels;
        this.ypixels = ypixels;
        this.xres = xres;
        this.yres = yres;
        this.objnum = objnum;
      }
    }

    native Object[] XgetImageResolution(Pdf pdf, double res, boolean inline)
        throws CpdfError;

    /** Returns every use of an image whose resolution is below
    <code>min_required_resolution</code> (so a very high value returns all
    uses), including inline images if <code>inline</code> is true.
    @param pdf PDF document
    @param min_required_resolution minimum required resolution in dpi
    @param inline include inline images
    @return the image uses
    @throws CpdfError on error */
    public ImageResolution[] getImageResolution(Pdf pdf,
                                                double min_required_resolution,
                                                boolean inline)
        throws CpdfError
    {
        Object[] cols = XgetImageResolution(pdf, min_required_resolution,
                                            inline);
        int[] pages = (int[]) cols[0];
        String[] names = decodeUTF8s(cols[1]);
        int[] xpixels = (int[]) cols[2];
        int[] ypixels = (int[]) cols[3];
        double[] xres = (double[]) cols[4];
        double[] yres = (double[]) cols[5];
        int[] objnums = (int[]) cols[6];
        ImageResolution[] r = new ImageResolution[pages.length];
        for (int x = 0; x < r.length; x++)
            r[x] = new ImageResolution(pages[x], names[x], xpixels[x],
                                       ypixels[x], xres[x], yres[x],
                                       objnums[x]);
        return r;
    }

    /** Returns image resolution data in JSON format, including inline images
    if <code>inline</code> is true.
    @param pdf PDF document
    @param min_required_resolution minimum required resolution in dpi
    @param inline include inline images
    @return the JSON data
    @throws CpdfError on error */
    public native byte[] imageResolutionJSON(Pdf pdf,
                                             double min_required_resolution,
                                             boolean inline)
        throws CpdfError;

    /** Returns image data in JSON format, including inline images if
    <code>inline</code> is true.
    @param pdf PDF document
    @param inline include inline images
    @return the JSON data
    @throws CpdfError on error */
    public native byte[] imagesJSON(Pdf pdf, boolean inline) throws CpdfError;

    native void XextractImages(Pdf pdf, byte[] range, byte[] output_spec,
                               boolean merge_masks, boolean inline)
        throws CpdfError;

    /** Extracts the images on pages in the range to files.
    <code>output_spec</code> is as for cpdf's <code>-extract-images
    -o</code>, e.g <code>"out/image%%%"</code> to number them. If
    <code>merge_masks</code> is true, soft masks are combined with their
    images. If <code>inline</code> is true, inline images are extracted too.
    @param pdf PDF document
    @param range page range
    @param output_spec output specification
    @param merge_masks merge soft masks
    @param inline extract inline images
    @throws CpdfError on error */
    public void extractImages(Pdf pdf, String range, String output_spec,
                              boolean merge_masks, boolean inline)
        throws CpdfError
    {
        XextractImages(pdf, encodeUTF8(range), encodeUTF8(output_spec),
                       merge_masks, inline);
    }

    native void XextractSingleImage(Pdf pdf, int objnum, byte[] filename,
                                    boolean merge_masks)
        throws CpdfError;

    /** Extracts the image with the given object number (as returned by
    {@link #imagesJSON(Pdf, boolean) imagesJSON}) to the given file (without
    extension).
    @param pdf PDF document
    @param objnum object number
    @param filename file name, without extension
    @param merge_masks merge soft masks
    @throws CpdfError on error */
    public void extractSingleImage(Pdf pdf, int objnum, String filename,
                                   boolean merge_masks)
        throws CpdfError
    {
        XextractSingleImage(pdf, objnum, encodeUTF8(filename), merge_masks);
    }

    native void XprocessImages(Pdf pdf, byte[] range, double jpeg_quality,
                               double jpeg_quality_lossless,
                               double jpeg2000_quality_lossless,
                               byte[] onebppmethod, double dpi_threshold,
                               double resample_factor,
                               double jpeg_to_jpeg_scale,
                               double jpeg_to_jpeg_dpi, boolean force)
        throws CpdfError;

    /** Recompresses or resamples images on pages in the range. Qualities are
    0..100, with 101 meaning "do not convert" for the lossless options.
    <code>onebppmethod</code> is <code>"JBIG2"</code>,
    <code>"JBIG2Lossy"</code>, <code>"CCITT"</code>, <code>"CCITTG4"</code>
    or <code>"None"</code>. <code>resample_factor</code> is a percentage (101
    means do not resample) applied to images above <code>dpi_threshold</code>
    dpi (0 means all). <code>jpeg_to_jpeg_scale</code> (percentage, 100 =
    none) and <code>jpeg_to_jpeg_dpi</code> (0 = none) rescale JPEGs.
    <code>force</code> processes images even if the result is larger. Needs
    ImageMagick for most operations, and jbig2enc for JBIG2; see {@link
    #setToolPath(String, String) setToolPath}.
    @param pdf PDF document
    @param range page range
    @param jpeg_quality JPEG quality
    @param jpeg_quality_lossless JPEG quality for lossless images
    @param jpeg2000_quality_lossless JPEG2000 quality for lossless images
    @param onebppmethod method for 1bpp images
    @param dpi_threshold dpi threshold
    @param resample_factor resample factor
    @param jpeg_to_jpeg_scale JPEG to JPEG scale
    @param jpeg_to_jpeg_dpi JPEG to JPEG dpi
    @param force force processing
    @throws CpdfError on error */
    public void processImages(Pdf pdf, String range, double jpeg_quality,
                              double jpeg_quality_lossless,
                              double jpeg2000_quality_lossless,
                              String onebppmethod, double dpi_threshold,
                              double resample_factor,
                              double jpeg_to_jpeg_scale,
                              double jpeg_to_jpeg_dpi, boolean force)
        throws CpdfError
    {
        XprocessImages(pdf, encodeUTF8(range), jpeg_quality,
                       jpeg_quality_lossless, jpeg2000_quality_lossless,
                       encodeUTF8(onebppmethod), dpi_threshold,
                       resample_factor, jpeg_to_jpeg_scale, jpeg_to_jpeg_dpi,
                       force);
    }

    native void Xrasterize(Pdf pdf, byte[] range, byte[] device,
                           double resolution)
        throws CpdfError;

    /** Replaces pages in the range with images of themselves, using
    Ghostscript. <code>device</code> is a Ghostscript device, e.g
    <code>"png16m"</code>, <code>"png16malpha"</code>,
    <code>"pnggray"</code>, <code>"pngmono"</code>, <code>"jpeg"</code>,
    <code>"jpeggray"</code>. Resolution is in dpi.
    @param pdf PDF document
    @param range page range
    @param device Ghostscript device
    @param resolution resolution in dpi
    @throws CpdfError on error */
    public void rasterize(Pdf pdf, String range, String device,
                          double resolution)
        throws CpdfError
    {
        Xrasterize(pdf, encodeUTF8(range), encodeUTF8(device), resolution);
    }

    native void XoutputImages(Pdf pdf, byte[] range, byte[] output_spec,
                              byte[] device, double resolution)
        throws CpdfError;

    /** Renders pages in the range to image files using Ghostscript.
    <code>output_spec</code> is as for cpdf's <code>-output-image -o</code>,
    e.g <code>"out/page%%%.png"</code>.
    @param pdf PDF document
    @param range page range
    @param output_spec output specification
    @param device Ghostscript device, as for {@link #rasterize(Pdf, String,
    String, double) rasterize}
    @param resolution resolution in dpi
    @throws CpdfError on error */
    public void outputImages(Pdf pdf, String range, String output_spec,
                             String device, double resolution)
        throws CpdfError
    {
        XoutputImages(pdf, encodeUTF8(range), encodeUTF8(output_spec),
                      encodeUTF8(device), resolution);
    }

    /* CHAPTER 14. Fonts */

    /** A use of a font on a page. */
    public static class Font
    {
      /** Page number */
      public int page;
      /** Font name */
      public String name;
      /** Font type, e.g "/TrueType" */
      public String type;
      /** Encoding */
      public String encoding;

      /** Build a font.
      @param page page number
      @param name font name
      @param type font type, e.g "/TrueType"
      @param encoding encoding */
      public Font(int page, String name, String type, String encoding)
      {
        this.page = page;
        this.name = name;
        this.type = type;
        this.encoding = encoding;
      }
    }

    native Object[] XgetFonts(Pdf pdf) throws CpdfError;

    /** Returns the fonts used on each page of a PDF.
    @param pdf PDF document
    @return the fonts
    @throws CpdfError on error */
    public Font[] getFonts(Pdf pdf) throws CpdfError
    {
        Object[] cols = XgetFonts(pdf);
        int[] pages = (int[]) cols[0];
        String[] names = decodeUTF8s(cols[1]);
        String[] types = decodeUTF8s(cols[2]);
        String[] encodings = decodeUTF8s(cols[3]);
        Font[] r = new Font[pages.length];
        for (int x = 0; x < r.length; x++)
            r[x] = new Font(pages[x], names[x], types[x], encodings[x]);
        return r;
    }

    /** Returns JSON data for the font list.
    @param pdf PDF document
    @return the JSON data
    @throws CpdfError on error */
    public native byte[] fontsJSON(Pdf pdf) throws CpdfError;

    /** Removes all font data from a file.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void removeFonts(Pdf pdf) throws CpdfError;

    native void XcopyFont(Pdf from, Pdf to, byte[] range, int pagenumber,
                          byte[] fontname)
        throws CpdfError;

    /** Copies the font with the given resource name (e.g <code>"/F0"</code>,
    as reported by {@link #getFonts(Pdf) getFonts}) from the given page of the
    'from' PDF to the pages in the range of the 'to' PDF. The name may be a
    chain through Form XObjects, e.g <code>"/X1/F0"</code>. The new font is
    stored under its /BaseFont name. It is an error if the font is not found.
    @param from PDF document to copy from
    @param to PDF document to copy to
    @param range page range
    @param pagenumber page number of the font in 'from'
    @param fontname resource name of the font
    @throws CpdfError on error */
    public void copyFont(Pdf from, Pdf to, String range, int pagenumber,
                         String fontname)
        throws CpdfError
    {
        XcopyFont(from, to, encodeUTF8(range), pagenumber,
                  encodeUTF8(fontname));
    }

    /** A font which is used but not embedded. */
    public static class MissingFont
    {
      /** Page number */
      public int page;
      /** Resource name, e.g "/F0" */
      public String name;
      /** Font type, e.g "/Type1" */
      public String type;
      /** Base font, e.g "/Helvetica" */
      public String basefont;
      /** Encoding, or "Built-in" */
      public String encoding;

      /** Build a missing font.
      @param page page number
      @param name resource name, e.g "/F0"
      @param type font type, e.g "/Type1"
      @param basefont base font, e.g "/Helvetica"
      @param encoding encoding, or "Built-in" */
      public MissingFont(int page, String name, String type, String basefont,
                         String encoding)
      {
        this.page = page;
        this.name = name;
        this.type = type;
        this.basefont = basefont;
        this.encoding = encoding;
      }
    }

    native Object[] XgetMissingFonts(Pdf pdf, byte[] range) throws CpdfError;

    /** Returns the fonts used but not embedded on the given pages.
    @param pdf PDF document
    @param range page range
    @return the missing fonts
    @throws CpdfError on error */
    public MissingFont[] getMissingFonts(Pdf pdf, String range)
        throws CpdfError
    {
        Object[] cols = XgetMissingFonts(pdf, encodeUTF8(range));
        int[] pages = (int[]) cols[0];
        String[] names = decodeUTF8s(cols[1]);
        String[] types = decodeUTF8s(cols[2]);
        String[] basefonts = decodeUTF8s(cols[3]);
        String[] encodings = decodeUTF8s(cols[4]);
        MissingFont[] r = new MissingFont[pages.length];
        for (int x = 0; x < r.length; x++)
            r[x] = new MissingFont(pages[x], names[x], types[x], basefonts[x],
                                   encodings[x]);
        return r;
    }

    native void XembedMissingFonts(byte[] infile, byte[] outfile)
        throws CpdfError;

    /** Embeds missing fonts by running the file through Ghostscript, writing
    the result to <code>outfile</code>. Set the path to gs with {@link
    #setToolPath(String, String) setToolPath} if it is not on the PATH.
    @param infile input file name
    @param outfile output file name
    @throws CpdfError on error */
    public void embedMissingFonts(String infile, String outfile)
        throws CpdfError
    {
        XembedMissingFonts(encodeUTF8(infile), encodeUTF8(outfile));
    }

    native byte[] XextractFontFile(Pdf pdf, int pagenumber, byte[] fontname)
        throws CpdfError;

    /** Returns the embedded font file of the given font on the given page.
    The font is given by its resource name (e.g <code>"/F0"</code>, or a chain
    through Form XObjects, e.g <code>"/X1/F0"</code>) or its base font name
    (e.g <code>"/Times-Italic"</code>). It is an error if the font is not
    found or not embedded.
    @param pdf PDF document
    @param pagenumber page number
    @param fontname font name
    @return the font file
    @throws CpdfError on error */
    public byte[] extractFontFile(Pdf pdf, int pagenumber, String fontname)
        throws CpdfError
    {
        return XextractFontFile(pdf, pagenumber, encodeUTF8(fontname));
    }

    /** An entry in a font's encoding table. */
    public static class FontTableEntry
    {
      /** Character code, 0-255 */
      public int code;
      /** Unicode codepoint in hex, e.g "0041", "" if unknown */
      public String unicode;
      /** The character as UTF8, or "&lt;nonprintable&gt;" */
      public String utf8;
      /** Unicode character name, e.g "LATIN CAPITAL LETTER A" */
      public String unicodename;
      /** Glyph name, e.g "A" */
      public String glyphname;

      /** Build a font table entry.
      @param code character code, 0-255
      @param unicode unicode codepoint in hex, e.g "0041", "" if unknown
      @param utf8 the character, or "&lt;nonprintable&gt;"
      @param unicodename unicode character name, e.g "LATIN CAPITAL LETTER A"
      @param glyphname glyph name, e.g "A" */
      public FontTableEntry(int code, String unicode, String utf8,
                            String unicodename, String glyphname)
      {
        this.code = code;
        this.unicode = unicode;
        this.utf8 = utf8;
        this.unicodename = unicodename;
        this.glyphname = glyphname;
      }
    }

    native Object[] XgetFontTable(Pdf pdf, int pagenumber, byte[] fontname)
        throws CpdfError;

    /** Returns the encoding table of the given font (named as for {@link
    #extractFontFile(Pdf, int, String) extractFontFile}) on the given page, as
    <code>cpdf -print-font-table</code> does: an entry for each code which
    maps to a glyph.
    @param pdf PDF document
    @param pagenumber page number
    @param fontname font name
    @return the font table
    @throws CpdfError on error */
    public FontTableEntry[] getFontTable(Pdf pdf, int pagenumber,
                                         String fontname)
        throws CpdfError
    {
        Object[] cols = XgetFontTable(pdf, pagenumber, encodeUTF8(fontname));
        int[] codes = (int[]) cols[0];
        String[] unicodes = decodeUTF8s(cols[1]);
        String[] utf8s = decodeUTF8s(cols[2]);
        String[] unicodenames = decodeUTF8s(cols[3]);
        String[] glyphnames = decodeUTF8s(cols[4]);
        FontTableEntry[] r = new FontTableEntry[codes.length];
        for (int x = 0; x < r.length; x++)
            r[x] = new FontTableEntry(codes[x], unicodes[x], utf8s[x],
                                      unicodenames[x], glyphnames[x]);
        return r;
    }

    /* CHAPTER 15. PDF and JSON */

    /** Sets the JSON output format. If true, the newer UTF8 format is used.
    Default: false.
    @param utf8 use UTF8 format
    @throws CpdfError on error */
    public native void JSONUTF8(boolean utf8) throws CpdfError;

    native void XoutputJSON(byte[] filename, boolean parse_content,
                            boolean no_stream_data, boolean decompress_streams,
                            Pdf pdf)
        throws CpdfError;

    /** Outputs a PDF in JSON format to the given filename. If
    <code>parse_content</code> is true, page content is parsed. If
    <code>no_stream_data</code> is true, all stream data is suppressed
    entirely. If <code>decompress_streams</code> is true, streams are
    decompressed.
    @param filename file name
    @param parse_content parse page content
    @param no_stream_data suppress stream data
    @param decompress_streams decompress streams
    @param pdf PDF document
    @throws CpdfError on error */
    public void outputJSON(String filename, boolean parse_content,
                           boolean no_stream_data, boolean decompress_streams,
                           Pdf pdf)
        throws CpdfError
    {
        XoutputJSON(encodeUTF8(filename), parse_content, no_stream_data,
                    decompress_streams, pdf);
    }

    /** Like {@link #outputJSON(String, boolean, boolean, boolean, Pdf)
    outputJSON}, but it writes to an array of bytes in memory.
    @param pdf PDF document
    @param parse_content parse page content
    @param no_stream_data suppress stream data
    @param decompress_streams decompress streams
    @return the JSON data
    @throws CpdfError on error */
    public native byte[] outputJSONMemory(Pdf pdf, boolean parse_content,
                                          boolean no_stream_data,
                                          boolean decompress_streams)
        throws CpdfError;

    native Pdf XfromJSON(byte[] filename) throws CpdfError;

    /** Loads a PDF from a JSON file given its filename.
    @param filename file name
    @return the PDF document
    @throws CpdfError on error */
    public Pdf fromJSON(String filename) throws CpdfError
    {
        return XfromJSON(encodeUTF8(filename));
    }

    /** Loads a PDF from a JSON file in memory.
    @param data the JSON data
    @return the PDF document
    @throws CpdfError on error */
    public native Pdf fromJSONMemory(byte[] data) throws CpdfError;

    native byte[] XpageContentJSON(Pdf pdf, byte[] range) throws CpdfError;

    /** Returns the content of pages in the range, interpreted, as JSON.
    @param pdf PDF document
    @param range page range
    @return the JSON data
    @throws CpdfError on error */
    public byte[] pageContentJSON(Pdf pdf, String range) throws CpdfError
    {
        return XpageContentJSON(pdf, encodeUTF8(range));
    }

    /* CHAPTER 16. Optional Content Groups */

    native Object[] XgetOCGList(Pdf pdf) throws CpdfError;

    /** Returns the names of the optional content groups in a PDF.
    @param pdf PDF document
    @return the names
    @throws CpdfError on error */
    public String[] getOCGList(Pdf pdf) throws CpdfError
    {
        return decodeUTF8s(XgetOCGList(pdf));
    }

    native void XOCGRename(Pdf pdf, byte[] f, byte[] t) throws CpdfError;

    /** Renames an optional content group.
    @param pdf PDF document
    @param f old name
    @param t new name
    @throws CpdfError on error */
    public void OCGRename(Pdf pdf, String f, String t) throws CpdfError
    {
        XOCGRename(pdf, encodeUTF8(f), encodeUTF8(t));
    }

    /** Ensures that every optional content group appears in the OCG order
    list.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void OCGOrderAll(Pdf pdf) throws CpdfError;

    /** Removes all optional content from a document.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void OCGRemove(Pdf pdf) throws CpdfError;

    native void XOCGReplace(Pdf pdf, byte[] filename) throws CpdfError;

    /** Replaces the optional content information of a document with that from
    a JSON file in the format output by <code>cpdf -ocg-list-json</code>.
    @param pdf PDF document
    @param filename file name
    @throws CpdfError on error */
    public void OCGReplace(Pdf pdf, String filename) throws CpdfError
    {
        XOCGReplace(pdf, encodeUTF8(filename));
    }

    /** Coalesces optional content groups. For example, if we merge or stamp
    two files both with an OCG called "Layer 1", we will have two different
    optional content groups. This function will merge the two into a single
    optional content group.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void OCGCoalesce(Pdf pdf) throws CpdfError;

    /* CHAPTER 17. Creating New PDFs */

    /** Creates a blank document with pages of the given width (in points),
    height (in points), and number of pages.
    @param w width in points
    @param h height in points
    @param pages number of pages
    @return the PDF document
    @throws CpdfError on error */
    public native Pdf blankDocument(double w, double h, int pages)
        throws CpdfError;

    /** Makes a blank document given a page size and number of pages.
    @param papersize paper size, e.g {@link #a4portrait a4portrait}
    @param pages number of pages
    @return the PDF document
    @throws CpdfError on error */
    public native Pdf blankDocumentPaper(int papersize, int pages)
        throws CpdfError;

    native Pdf XtextToPDF(double w, double h, byte[] font, double fontsize,
                          double r, double g, double b, double margin,
                          byte[] filename)
        throws CpdfError;

    /** Typesets a UTF8 text file ragged right on a page of size w * h in
    points in the given font, font size and colour, with the given margin in
    points (negative for the default).
    @param w width in points
    @param h height in points
    @param font font
    @param fontsize font size
    @param r red component of colour, 0.0 - 1.0
    @param g green component of colour, 0.0 - 1.0
    @param b blue component of colour, 0.0 - 1.0
    @param margin margin in points, or negative for the default
    @param filename file name
    @return the PDF document
    @throws CpdfError on error */
    public Pdf textToPDF(double w, double h, String font, double fontsize,
                         double r, double g, double b, double margin,
                         String filename)
        throws CpdfError
    {
        return XtextToPDF(w, h, encodeUTF8(font), fontsize, r, g, b, margin,
                          encodeUTF8(filename));
    }

    native Pdf XtextToPDFMemory(double w, double h, byte[] font,
                                double fontsize, double r, double g, double b,
                                double margin, byte[] data)
        throws CpdfError;

    /** As {@link #textToPDF(double, double, String, double, double, double,
    double, double, String) textToPDF}, but reading the text from memory.
    @param w width in points
    @param h height in points
    @param font font
    @param fontsize font size
    @param r red component of colour, 0.0 - 1.0
    @param g green component of colour, 0.0 - 1.0
    @param b blue component of colour, 0.0 - 1.0
    @param margin margin in points, or negative for the default
    @param data the UTF8 text
    @return the PDF document
    @throws CpdfError on error */
    public Pdf textToPDFMemory(double w, double h, String font,
                               double fontsize, double r, double g, double b,
                               double margin, byte[] data)
        throws CpdfError
    {
        return XtextToPDFMemory(w, h, encodeUTF8(font), fontsize, r, g, b,
                                margin, data);
    }

    native Pdf XtextToPDFPaper(int papersize, byte[] font, double fontsize,
                               double r, double g, double b, double margin,
                               byte[] filename)
        throws CpdfError;

    /** As {@link #textToPDF(double, double, String, double, double, double,
    double, double, String) textToPDF}, but using a paper size.
    @param papersize paper size, e.g {@link #a4portrait a4portrait}
    @param font font
    @param fontsize font size
    @param r red component of colour, 0.0 - 1.0
    @param g green component of colour, 0.0 - 1.0
    @param b blue component of colour, 0.0 - 1.0
    @param margin margin in points, or negative for the default
    @param filename file name
    @return the PDF document
    @throws CpdfError on error */
    public Pdf textToPDFPaper(int papersize, String font, double fontsize,
                              double r, double g, double b, double margin,
                              String filename)
        throws CpdfError
    {
        return XtextToPDFPaper(papersize, encodeUTF8(font), fontsize, r, g, b,
                               margin, encodeUTF8(filename));
    }

    native Pdf XtextToPDFPaperMemory(int papersize, byte[] font,
                                     double fontsize, double r, double g,
                                     double b, double margin, byte[] data)
        throws CpdfError;

    /** As {@link #textToPDFPaper(int, String, double, double, double, double,
    double, String) textToPDFPaper}, but reading the text from memory.
    @param papersize paper size, e.g {@link #a4portrait a4portrait}
    @param font font
    @param fontsize font size
    @param r red component of colour, 0.0 - 1.0
    @param g green component of colour, 0.0 - 1.0
    @param b blue component of colour, 0.0 - 1.0
    @param margin margin in points, or negative for the default
    @param data the UTF8 text
    @return the PDF document
    @throws CpdfError on error */
    public Pdf textToPDFPaperMemory(int papersize, String font,
                                    double fontsize, double r, double g,
                                    double b, double margin, byte[] data)
        throws CpdfError
    {
        return XtextToPDFPaperMemory(papersize, encodeUTF8(font), fontsize, r,
                                     g, b, margin, data);
    }

    native Pdf XfromPNG(byte[] filename) throws CpdfError;

    /** Builds a PDF from a non-interlaced non-transparent PNG.
    @param filename file name
    @return the PDF document
    @throws CpdfError on error */
    public Pdf fromPNG(String filename) throws CpdfError
    {
        return XfromPNG(encodeUTF8(filename));
    }

    /** Builds a PDF from a non-interlaced non-transparent PNG held in memory.
    @param data the PNG file
    @return the PDF document
    @throws CpdfError on error */
    public native Pdf fromPNGMemory(byte[] data) throws CpdfError;

    native Pdf XfromJPEG(byte[] filename) throws CpdfError;

    /** Builds a PDF from a JPEG.
    @param filename file name
    @return the PDF document
    @throws CpdfError on error */
    public Pdf fromJPEG(String filename) throws CpdfError
    {
        return XfromJPEG(encodeUTF8(filename));
    }

    /** Builds a PDF from a JPEG held in memory.
    @param data the JPEG file
    @return the PDF document
    @throws CpdfError on error */
    public native Pdf fromJPEGMemory(byte[] data) throws CpdfError;

    native Pdf XblankDocumentPDFUA(int subformat, byte[] title, int papersize,
                                   int pages)
        throws CpdfError;

    /** Creates a blank PDF/UA document of the given subformat with the given
    title, paper size and number of pages.
    @param subformat subformat, e.g {@link #PDFUA1 PDFUA1}
    @param title title
    @param papersize paper size, e.g {@link #a4portrait a4portrait}
    @param pages number of pages
    @return the PDF document
    @throws CpdfError on error */
    public Pdf blankDocumentPDFUA(int subformat, String title, int papersize,
                                  int pages)
        throws CpdfError
    {
        return XblankDocumentPDFUA(subformat, encodeUTF8(title), papersize,
                                   pages);
    }

    native void Xportfolio(Pdf pdf, byte[][] filenames, byte[][] relationships,
                           byte[][] descriptions)
        throws CpdfError;

    /** Makes the PDF into a PDF portfolio containing the files given.
    <code>relationships</code> and <code>descriptions</code> are arrays of the
    same length as <code>filenames</code>, any element of which may be
    <code>""</code>.
    @param pdf PDF document
    @param filenames file names
    @param relationships associated file relationships, e.g
    <code>"Source"</code>
    @param descriptions descriptions
    @throws CpdfError on error */
    public void portfolio(Pdf pdf, String[] filenames, String[] relationships,
                          String[] descriptions)
        throws CpdfError
    {
        Xportfolio(pdf, encodeUTF8s(filenames), encodeUTF8s(relationships),
                   encodeUTF8s(descriptions));
    }

    /* CHAPTER 18. Drawing on PDFs */

    /** Sets up the drawing process. It must be called before any other draw*
    function.
    @throws CpdfError on error */
    public native void drawBegin() throws CpdfError;

    native void XdrawEnd(Pdf pdf, byte[] range) throws CpdfError;

    /** Commits the drawing to the given PDF on pages in the given range.
    @param pdf PDF document
    @param range page range
    @throws CpdfError on error */
    public void drawEnd(Pdf pdf, String range) throws CpdfError
    {
        XdrawEnd(pdf, encodeUTF8(range));
    }

    native void XdrawEndExtended(Pdf pdf, byte[] range, boolean underneath,
                                 int bates, byte[] filename)
        throws CpdfError;

    /** The same as {@link #drawEnd(Pdf, String) drawEnd}, but provides the
    special parameters which may be required when using {@link
    #drawSText(String) drawSText}.
    @param pdf PDF document
    @param range page range
    @param underneath draw underneath existing content
    @param bates starting Bates number
    @param filename file name
    @throws CpdfError on error */
    public void drawEndExtended(Pdf pdf, String range, boolean underneath,
                                int bates, String filename)
        throws CpdfError
    {
        XdrawEndExtended(pdf, encodeUTF8(range), underneath, bates,
                         encodeUTF8(filename));
    }

    /** Adds a rectangle to the current path.
    @param x x
    @param y y
    @param w width
    @param h height
    @throws CpdfError on error */
    public native void drawRect(double x, double y, double w, double h)
        throws CpdfError;

    /** Moves the current point to (x, y).
    @param x x
    @param y y
    @throws CpdfError on error */
    public native void drawTo(double x, double y) throws CpdfError;

    /** Adds a line from the current point to (x, y) to the current path.
    @param x x
    @param y y
    @throws CpdfError on error */
    public native void drawLine(double x, double y) throws CpdfError;

    /** Adds a bezier curve to the current path.
    @param x1 x1
    @param y1 y1
    @param x2 x2
    @param y2 y2
    @param x3 x3
    @param y3 y3
    @throws CpdfError on error */
    public native void drawBez(double x1, double y1, double x2, double y2,
                               double x3, double y3)
        throws CpdfError;

    /** Adds a bezier curve with (x1, y1) = current point.
    @param x2 x2
    @param y2 y2
    @param x3 x3
    @param y3 y3
    @throws CpdfError on error */
    public native void drawBez23(double x2, double y2, double x3, double y3)
        throws CpdfError;

    /** Adds a bezier curve with (x3, y3) = new current point.
    @param x1 x1
    @param y1 y1
    @param x3 x3
    @param y3 y3
    @throws CpdfError on error */
    public native void drawBez13(double x1, double y1, double x3, double y3)
        throws CpdfError;

    /** Adds a circle to the current path.
    @param x x
    @param y y
    @param r radius
    @throws CpdfError on error */
    public native void drawCircle(double x, double y, double r)
        throws CpdfError;

    /** Strokes the current path, and clears it.
    @throws CpdfError on error */
    public native void drawStroke() throws CpdfError;

    /** Fills the current path with a non-zero winding rule, and clears it.
    @throws CpdfError on error */
    public native void drawFill() throws CpdfError;

    /** Fills the current path with an even-odd winding rule, and clears it.
    @throws CpdfError on error */
    public native void drawFillEo() throws CpdfError;

    /** Fills and then strokes the current path with a non-zero winding rule,
    and clears it.
    @throws CpdfError on error */
    public native void drawStrokeFill() throws CpdfError;

    /** Fills and then strokes the current path with an even-odd winding rule,
    and clears it.
    @throws CpdfError on error */
    public native void drawStrokeFillEo() throws CpdfError;

    /** Closes the current path by appending a straight line segment from the
    current point to the starting point of the subpath.
    @throws CpdfError on error */
    public native void drawClose() throws CpdfError;

    /** Uses the current path as a clipping region, using the non-zero winding
    rule.
    @throws CpdfError on error */
    public native void drawClip() throws CpdfError;

    /** Uses the current path as a clipping region, using the even-odd winding
    rule.
    @throws CpdfError on error */
    public native void drawClipEo() throws CpdfError;

    /** Changes to a greyscale stroke colourspace and sets the stroke colour.
    @param g grey
    @throws CpdfError on error */
    public native void drawStrokeColGrey(double g) throws CpdfError;

    /** Changes to an RGB stroke colourspace and sets the stroke colour.
    @param r red
    @param g green
    @param b blue
    @throws CpdfError on error */
    public native void drawStrokeColRGB(double r, double g, double b)
        throws CpdfError;

    /** Changes to a CYMK stroke colourspace and sets the stroke colour.
    @param c cyan
    @param y yellow
    @param m magenta
    @param k black
    @throws CpdfError on error */
    public native void drawStrokeColCYMK(double c, double y, double m,
                                         double k)
        throws CpdfError;

    /** Changes to a greyscale fill colourspace and sets the fill colour.
    @param g grey
    @throws CpdfError on error */
    public native void drawFillColGrey(double g) throws CpdfError;

    /** Changes to an RGB fill colourspace and sets the fill colour.
    @param r red
    @param g green
    @param b blue
    @throws CpdfError on error */
    public native void drawFillColRGB(double r, double g, double b)
        throws CpdfError;

    /** Changes to a CYMK fill colourspace and sets the fill colour.
    @param c cyan
    @param y yellow
    @param m magenta
    @param k black
    @throws CpdfError on error */
    public native void drawFillColCYMK(double c, double y, double m, double k)
        throws CpdfError;

    /** Sets the line thickness.
    @param thickness thickness
    @throws CpdfError on error */
    public native void drawThick(double thickness) throws CpdfError;

    /** Sets the line cap.
    @param captype line cap, e.g {@link #capButt capButt}
    @throws CpdfError on error */
    public native void drawCap(int captype) throws CpdfError;

    /** Sets the line join type.
    @param jointype line join, e.g {@link #joinMiter joinMiter}
    @throws CpdfError on error */
    public native void drawJoin(int jointype) throws CpdfError;

    /** Sets the miter limit.
    @param m miter limit
    @throws CpdfError on error */
    public native void drawMiter(double m) throws CpdfError;

    native void XdrawDash(byte[] dash) throws CpdfError;

    /** Sets the line dash style, e.g <code>"30 20 10"</code>.
    @param dash dash description
    @throws CpdfError on error */
    public void drawDash(String dash) throws CpdfError
    {
        XdrawDash(encodeUTF8(dash));
    }

    /** Saves the current graphics state on the stack.
    @throws CpdfError on error */
    public native void drawPush() throws CpdfError;

    /** Restores the graphics state from the stack.
    @throws CpdfError on error */
    public native void drawPop() throws CpdfError;

    /** Appends the given matrix to the Current Transformation Matrix.
    @param a a
    @param b b
    @param c c
    @param d d
    @param e e
    @param f f
    @throws CpdfError on error */
    public native void drawMatrix(double a, double b, double c, double d,
                                  double e, double f)
        throws CpdfError;

    /** Appends a translation by (tx, ty) to the Current Transformation
    Matrix.
    @param tx x translation
    @param ty y translation
    @throws CpdfError on error */
    public native void drawMTrans(double tx, double ty) throws CpdfError;

    /** Appends a rotation by a around (x, y) to the Current Transformation
    Matrix.
    @param x x
    @param y y
    @param a angle
    @throws CpdfError on error */
    public native void drawMRot(double x, double y, double a) throws CpdfError;

    /** Appends a scaling by (sx, sy) around (x, y) to the Current
    Transformation Matrix.
    @param x x
    @param y y
    @param sx x scale
    @param sy y scale
    @throws CpdfError on error */
    public native void drawMScale(double x, double y, double sx, double sy)
        throws CpdfError;

    /** Appends an X shearing of angle a around (x, y) to the Current
    Transformation Matrix.
    @param x x
    @param y y
    @param a angle
    @throws CpdfError on error */
    public native void drawMShearX(double x, double y, double a)
        throws CpdfError;

    /** Appends a Y shearing of angle a around (x, y) to the Current
    Transformation Matrix.
    @param x x
    @param y y
    @param a angle
    @throws CpdfError on error */
    public native void drawMShearY(double x, double y, double a)
        throws CpdfError;

    /** Sets the XObject bounding box.
    @param x x
    @param y y
    @param w width
    @param h height
    @throws CpdfError on error */
    public native void drawXObjBBox(double x, double y, double w, double h)
        throws CpdfError;

    native void XdrawXObj(byte[] name) throws CpdfError;

    /** Begins the storing of an XObject.
    @param name name
    @throws CpdfError on error */
    public void drawXObj(String name) throws CpdfError
    {
        XdrawXObj(encodeUTF8(name));
    }

    /** Ends the storing of an XObject.
    @throws CpdfError on error */
    public native void drawEndXObj() throws CpdfError;

    native void XdrawUse(byte[] name) throws CpdfError;

    /** Uses the named XObject.
    @param name name
    @throws CpdfError on error */
    public void drawUse(String name) throws CpdfError
    {
        XdrawUse(encodeUTF8(name));
    }

    native void XdrawJPEG(byte[] name, byte[] filename) throws CpdfError;

    /** Loads a JPEG from the given file, storing it under the given name.
    @param name name
    @param filename file name
    @throws CpdfError on error */
    public void drawJPEG(String name, String filename) throws CpdfError
    {
        XdrawJPEG(encodeUTF8(name), encodeUTF8(filename));
    }

    native void XdrawJPEGMemory(byte[] name, byte[] data) throws CpdfError;

    /** Loads a JPEG from memory, storing it under the given name.
    @param name name
    @param data the JPEG file
    @throws CpdfError on error */
    public void drawJPEGMemory(String name, byte[] data) throws CpdfError
    {
        XdrawJPEGMemory(encodeUTF8(name), data);
    }

    native void XdrawPNG(byte[] name, byte[] filename) throws CpdfError;

    /** Loads a non-interlaced non-transparent PNG from the given file,
    storing it under the given name.
    @param name name
    @param filename file name
    @throws CpdfError on error */
    public void drawPNG(String name, String filename) throws CpdfError
    {
        XdrawPNG(encodeUTF8(name), encodeUTF8(filename));
    }

    native void XdrawPNGMemory(byte[] name, byte[] data) throws CpdfError;

    /** Loads a non-interlaced non-transparent PNG from memory, storing it
    under the given name.
    @param name name
    @param data the PNG file
    @throws CpdfError on error */
    public void drawPNGMemory(String name, byte[] data) throws CpdfError
    {
        XdrawPNGMemory(encodeUTF8(name), data);
    }

    native void XdrawImage(byte[] name) throws CpdfError;

    /** Draws a stored image. To draw at the expected size, it is required to
    scale the Current Transformation Matrix by the width and height of the
    image.
    @param name name
    @throws CpdfError on error */
    public void drawImage(String name) throws CpdfError
    {
        XdrawImage(encodeUTF8(name));
    }

    /** Sets the fill opacity.
    @param n opacity
    @throws CpdfError on error */
    public native void drawFillOpacity(double n) throws CpdfError;

    /** Sets the stroke opacity.
    @param n opacity
    @throws CpdfError on error */
    public native void drawStrokeOpacity(double n) throws CpdfError;

    /** Begins a text section.
    @throws CpdfError on error */
    public native void drawBT() throws CpdfError;

    /** Ends a text section.
    @throws CpdfError on error */
    public native void drawET() throws CpdfError;

    native void XdrawFont(byte[] fontname) throws CpdfError;

    /** Sets the font.
    @param fontname font name
    @throws CpdfError on error */
    public void drawFont(String fontname) throws CpdfError
    {
        XdrawFont(encodeUTF8(fontname));
    }

    /** Sets the font size.
    @param n font size
    @throws CpdfError on error */
    public native void drawFontSize(double n) throws CpdfError;

    native void XdrawText(byte[] text) throws CpdfError;

    /** Draws text.
    @param text text
    @throws CpdfError on error */
    public void drawText(String text) throws CpdfError
    {
        XdrawText(encodeUTF8(text));
    }

    native void XdrawSText(byte[] text) throws CpdfError;

    /** Draws text with %Specials. You may need to use {@link
    #drawEndExtended(Pdf, String, boolean, int, String) drawEndExtended}
    instead of {@link #drawEnd(Pdf, String) drawEnd} later, to provide the
    extra information required.
    @param text text
    @throws CpdfError on error */
    public void drawSText(String text) throws CpdfError
    {
        XdrawSText(encodeUTF8(text));
    }

    /** Sets the leading.
    @param n leading
    @throws CpdfError on error */
    public native void drawLeading(double n) throws CpdfError;

    /** Sets the character spacing.
    @param n character spacing
    @throws CpdfError on error */
    public native void drawCharSpace(double n) throws CpdfError;

    /** Sets the word spacing.
    @param n word spacing
    @throws CpdfError on error */
    public native void drawWordSpace(double n) throws CpdfError;

    /** Sets the text scaling.
    @param n text scaling
    @throws CpdfError on error */
    public native void drawTextScale(double n) throws CpdfError;

    /** Sets the text rendering mode.
    @param n text rendering mode
    @throws CpdfError on error */
    public native void drawRenderMode(int n) throws CpdfError;

    /** Sets the text rise.
    @param n text rise
    @throws CpdfError on error */
    public native void drawRise(double n) throws CpdfError;

    /** Moves to the next line.
    @throws CpdfError on error */
    public native void drawNL() throws CpdfError;

    /** Moves to the next page, creating it if necessary, and setting the
    range to just that new page.
    @throws CpdfError on error */
    public native void drawNewPage() throws CpdfError;

    /* CHAPTER 19. Miscellaneous */

    native void Xdraft(Pdf pdf, byte[] range, boolean boxes) throws CpdfError;

    /** Removes images on the given pages, replacing them with crossed boxes
    if <code>boxes</code> is true.
    @param pdf PDF document
    @param range page range
    @param boxes replace images with crossed boxes
    @throws CpdfError on error */
    public void draft(Pdf pdf, String range, boolean boxes) throws CpdfError
    {
        Xdraft(pdf, encodeUTF8(range), boxes);
    }

    native void XremoveAllText(Pdf pdf, byte[] range) throws CpdfError;

    /** Removes all text from the given pages in a given document.
    @param pdf PDF document
    @param range page range
    @throws CpdfError on error */
    public void removeAllText(Pdf pdf, String range) throws CpdfError
    {
        XremoveAllText(pdf, encodeUTF8(range));
    }

    native void XblackText(Pdf pdf, byte[] range) throws CpdfError;

    /** Blackens all text on the given pages.
    @param pdf PDF document
    @param range page range
    @throws CpdfError on error */
    public void blackText(Pdf pdf, String range) throws CpdfError
    {
        XblackText(pdf, encodeUTF8(range));
    }

    native void XblackLines(Pdf pdf, byte[] range) throws CpdfError;

    /** Blackens all lines on the given pages.
    @param pdf PDF document
    @param range page range
    @throws CpdfError on error */
    public void blackLines(Pdf pdf, String range) throws CpdfError
    {
        XblackLines(pdf, encodeUTF8(range));
    }

    native void XblackFills(Pdf pdf, byte[] range) throws CpdfError;

    /** Blackens all fills on the given pages.
    @param pdf PDF document
    @param range page range
    @throws CpdfError on error */
    public void blackFills(Pdf pdf, String range) throws CpdfError
    {
        XblackFills(pdf, encodeUTF8(range));
    }

    native void XrevealText(Pdf pdf, byte[] range) throws CpdfError;

    /** Reveals hidden text on the given pages, such as the invisible text
    layer of an OCR'd scan, by removing all text rendering mode operators, so
    text is drawn in the default (fill) mode.
    @param pdf PDF document
    @param range page range
    @throws CpdfError on error */
    public void revealText(Pdf pdf, String range) throws CpdfError
    {
        XrevealText(pdf, encodeUTF8(range));
    }

    native Object[] XgetSpotColours(Pdf pdf) throws CpdfError;

    /** Returns the names of the separation (spot) colours used in a PDF,
    without duplicates.
    @param pdf PDF document
    @return the names
    @throws CpdfError on error */
    public String[] getSpotColours(Pdf pdf) throws CpdfError
    {
        return decodeUTF8s(XgetSpotColours(pdf));
    }

    native void XthinLines(Pdf pdf, byte[] range, double min_thickness)
        throws CpdfError;

    /** Thickens every line less than <code>min_thickness</code> to
    <code>min_thickness</code>. Thickness given in points.
    @param pdf PDF document
    @param range page range
    @param min_thickness minimum thickness
    @throws CpdfError on error */
    public void thinLines(Pdf pdf, String range, double min_thickness)
        throws CpdfError
    {
        XthinLines(pdf, encodeUTF8(range), min_thickness);
    }

    /** Copies the /ID from one document to another.
    @param from PDF document to copy from
    @param to PDF document to copy to
    @throws CpdfError on error */
    public native void copyId(Pdf from, Pdf to) throws CpdfError;

    /** Removes a document's /ID.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void removeId(Pdf pdf) throws CpdfError;

    /** Sets the minor version number of a document.
    @param pdf PDF document
    @param version minor version number
    @throws CpdfError on error */
    public native void setVersion(Pdf pdf, int version) throws CpdfError;

    /** Sets the full version number of a document.
    @param pdf PDF document
    @param major major version number
    @param minor minor version number
    @throws CpdfError on error */
    public native void setFullVersion(Pdf pdf, int major, int minor)
        throws CpdfError;

    native void XremoveDictEntry(Pdf pdf, byte[] key) throws CpdfError;

    /** Removes any dictionary entry with the given key anywhere in the
    document.
    @param pdf PDF document
    @param key key
    @throws CpdfError on error */
    public void removeDictEntry(Pdf pdf, String key) throws CpdfError
    {
        XremoveDictEntry(pdf, encodeUTF8(key));
    }

    native void XremoveDictEntrySearch(Pdf pdf, byte[] key, byte[] searchterm)
        throws CpdfError;

    /** Removes any dictionary entry with the given key whose value matches
    the given search term.
    @param pdf PDF document
    @param key key
    @param searchterm search term
    @throws CpdfError on error */
    public void removeDictEntrySearch(Pdf pdf, String key, String searchterm)
        throws CpdfError
    {
        XremoveDictEntrySearch(pdf, encodeUTF8(key), encodeUTF8(searchterm));
    }

    native void XreplaceDictEntry(Pdf pdf, byte[] key, byte[] newvalue)
        throws CpdfError;

    /** Replaces the value associated with the given key.
    @param pdf PDF document
    @param key key
    @param newvalue new value
    @throws CpdfError on error */
    public void replaceDictEntry(Pdf pdf, String key, String newvalue)
        throws CpdfError
    {
        XreplaceDictEntry(pdf, encodeUTF8(key), encodeUTF8(newvalue));
    }

    native void XreplaceDictEntrySearch(Pdf pdf, byte[] key, byte[] newvalue,
                                        byte[] searchterm)
        throws CpdfError;

    /** Replaces the value associated with the given key if the existing value
    matches the search term.
    @param pdf PDF document
    @param key key
    @param newvalue new value
    @param searchterm search term
    @throws CpdfError on error */
    public void replaceDictEntrySearch(Pdf pdf, String key, String newvalue,
                                       String searchterm)
        throws CpdfError
    {
        XreplaceDictEntrySearch(pdf, encodeUTF8(key), encodeUTF8(newvalue),
                                encodeUTF8(searchterm));
    }

    native byte[] XgetDictEntries(Pdf pdf, byte[] key) throws CpdfError;

    /** Returns a JSON array containing any and all values associated with the
    given key.
    @param pdf PDF document
    @param key key
    @return the JSON data
    @throws CpdfError on error */
    public byte[] getDictEntries(Pdf pdf, String key) throws CpdfError
    {
        return XgetDictEntries(pdf, encodeUTF8(key));
    }

    native void XremoveClipping(Pdf pdf, byte[] range) throws CpdfError;

    /** Removes all clipping from pages in the given range.
    @param pdf PDF document
    @param range page range
    @throws CpdfError on error */
    public void removeClipping(Pdf pdf, String range) throws CpdfError
    {
        XremoveClipping(pdf, encodeUTF8(range));
    }

    /** Removes all JavaScript.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void removeJavaScript(Pdf pdf) throws CpdfError;

    /** Removes article threads.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void removeArticleThreads(Pdf pdf) throws CpdfError;

    /** Removes page piece dictionaries.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void removePagePiece(Pdf pdf) throws CpdfError;

    /** Removes any search index.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void removeSearchIndex(Pdf pdf) throws CpdfError;

    /** Removes output intents.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void removeOutputIntents(Pdf pdf) throws CpdfError;

    /** Removes web capture information.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void removeWebCapture(Pdf pdf) throws CpdfError;

    /** Removes procedure sets.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void removeProcsets(Pdf pdf) throws CpdfError;

    /** Removes the interactive form and its fields.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void removeAcroForm(Pdf pdf) throws CpdfError;

    /** Removes page thumbnails.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void removeThumbnails(Pdf pdf) throws CpdfError;

    /** Removes comments in page content streams.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void removePageComments(Pdf pdf) throws CpdfError;

    /** Returns true if the document contains JavaScript.
    @param pdf PDF document
    @return true if the document contains JavaScript
    @throws CpdfError on error */
    public native boolean containsJavaScript(Pdf pdf) throws CpdfError;

    /** Removes attachments, JavaScript, metadata, link annotations,
    thumbnails, page comments and invisible text, and blanks the document
    information dictionary.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void sanitize(Pdf pdf) throws CpdfError;

    native void XremoveMarkedContent(Pdf pdf, byte[] range) throws CpdfError;

    /** Removes marked content from pages in the range.
    @param pdf PDF document
    @param range page range
    @throws CpdfError on error */
    public void removeMarkedContent(Pdf pdf, String range) throws CpdfError
    {
        XremoveMarkedContent(pdf, encodeUTF8(range));
    }

    /* Object specifications for the following functions are as for cpdf's
    -obj: an object number e.g "4", a chain of keys from the trailer e.g
    "/Root/Pages", from an object number e.g "4/Resources", or from a page e.g
    "P1/Contents". */

    native byte[] XgetObjJSON(Pdf pdf, byte[] objspec) throws CpdfError;

    /** Returns the object in JSON format. Object specifications are as for
    cpdf's <code>-obj</code>: an object number e.g <code>"4"</code>, a chain
    of keys from the trailer e.g <code>"/Root/Pages"</code>, from an object
    number e.g <code>"4/Resources"</code>, or from a page e.g
    <code>"P1/Contents"</code>.
    @param pdf PDF document
    @param objspec object specification
    @return the JSON data
    @throws CpdfError on error */
    public byte[] getObjJSON(Pdf pdf, String objspec) throws CpdfError
    {
        return XgetObjJSON(pdf, encodeUTF8(objspec));
    }

    native void XreplaceObj(Pdf pdf, byte[] chain, byte[] json)
        throws CpdfError;

    /** Replaces the object at the given chain of keys from the trailer, e.g
    <code>"/Root/PageMode"</code>, with the one given in CPDFJSON format, e.g
    <code>"{\"N\": \"/UseThumbs\"}"</code> for a name.
    @param pdf PDF document
    @param chain chain of keys
    @param json the object in CPDFJSON format
    @throws CpdfError on error */
    public void replaceObj(Pdf pdf, String chain, String json)
        throws CpdfError
    {
        XreplaceObj(pdf, encodeUTF8(chain), encodeUTF8(json));
    }

    native void XremoveObj(Pdf pdf, byte[] objnum) throws CpdfError;

    /** Removes the object with the given number, given as a string e.g
    <code>"4"</code>.
    @param pdf PDF document
    @param objnum object number
    @throws CpdfError on error */
    public void removeObj(Pdf pdf, String objnum) throws CpdfError
    {
        XremoveObj(pdf, encodeUTF8(objnum));
    }

    native byte[] XextractStream(Pdf pdf, byte[] objspec, boolean decompress)
        throws CpdfError;

    /** Returns the data of a stream object, optionally decompressed. Object
    specifications are as for {@link #getObjJSON(Pdf, String) getObjJSON}.
    @param pdf PDF document
    @param objspec object specification
    @param decompress decompress the stream
    @return the stream data
    @throws CpdfError on error */
    public byte[] extractStream(Pdf pdf, String objspec, boolean decompress)
        throws CpdfError
    {
        return XextractStream(pdf, encodeUTF8(objspec), decompress);
    }

    native void XreplaceStream(Pdf pdf, byte[] objspec, byte[] filename)
        throws CpdfError;

    /** Replaces the data of a stream object with the contents of the given
    file. Object specifications are as for {@link #getObjJSON(Pdf, String)
    getObjJSON}.
    @param pdf PDF document
    @param objspec object specification
    @param filename file name
    @throws CpdfError on error */
    public void replaceStream(Pdf pdf, String objspec, String filename)
        throws CpdfError
    {
        XreplaceStream(pdf, encodeUTF8(objspec), encodeUTF8(filename));
    }

    /* CHAPTER 20. Accessibility (PDF/UA) */

    native byte[] XverifyJSON(Pdf pdf, byte[] test) throws CpdfError;

    /** Runs the PDF/UA-1 Matterhorn protocol tests, or only the named one
    (e.g <code>"01-005"</code>) if <code>test</code> is not <code>""</code>,
    returning failures as a JSON array.
    @param pdf PDF document
    @param test test name, or <code>""</code> for all
    @return the JSON data
    @throws CpdfError on error */
    public byte[] verifyJSON(Pdf pdf, String test) throws CpdfError
    {
        return XverifyJSON(pdf, encodeUTF8(test));
    }

    /** Marks the document as conforming to PDF/UA-1 or PDF/UA-2. It does not
    check conformance.
    @param pdf PDF document
    @param subformat subformat, e.g {@link #PDFUA1 PDFUA1}
    @throws CpdfError on error */
    public native void markAs(Pdf pdf, int subformat) throws CpdfError;

    /** Removes any PDF/UA conformance mark.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void removeMark(Pdf pdf) throws CpdfError;

    /** Returns the structure tree as JSON.
    @param pdf PDF document
    @return the JSON data
    @throws CpdfError on error */
    public native byte[] extractStructTree(Pdf pdf) throws CpdfError;

    /** Replaces the structure tree with one, edited, from {@link
    #extractStructTree(Pdf) extractStructTree}.
    @param pdf PDF document
    @param data the JSON data
    @throws CpdfError on error */
    public native void replaceStructTree(Pdf pdf, byte[] data)
        throws CpdfError;

    /** Removes the whole structure tree.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void removeStructTree(Pdf pdf) throws CpdfError;

    /** Marks all page content as artifact.
    @param pdf PDF document
    @throws CpdfError on error */
    public native void markAsArtifact(Pdf pdf) throws CpdfError;

    /* CHAPTER 21. Redaction */

    /* Redaction is controlled by settings which persist between calls until
    changed or reset with redactReset. */

    /** Restores the default redaction settings. Redaction is controlled by
    settings which persist between calls until changed or reset with this
    function.
    @throws CpdfError on error */
    public native void redactReset() throws CpdfError;

    native void XredactSetSpecs(byte[] text, byte[] images,
                                byte[] inline_images, byte[] vectors,
                                byte[] annotations)
        throws CpdfError;

    /** Sets what happens to each kind of content within the redacted area.
    Each is <code>"leave"</code>, or <code>"remove"</code> or
    <code>"chop"</code> optionally followed by <code>",touches"</code>,
    <code>",encloses"</code> or <code>",covers&lt;n&gt;"</code> (n a
    percentage 0..99) e.g <code>"remove,encloses"</code>. Defaults: text
    <code>"remove,covers25"</code>, others <code>"leave"</code>.
    @param text text
    @param images images
    @param inline_images inline images
    @param vectors vectors
    @param annotations annotations
    @throws CpdfError on error */
    public void redactSetSpecs(String text, String images,
                               String inline_images, String vectors,
                               String annotations)
        throws CpdfError
    {
        XredactSetSpecs(encodeUTF8(text), encodeUTF8(images),
                        encodeUTF8(inline_images), encodeUTF8(vectors),
                        encodeUTF8(annotations));
    }

    native void XredactSetLinkSpecs(byte[] bookmarks, byte[] links,
                                    byte[] structure)
        throws CpdfError;

    /** Sets what happens to bookmarks and links (<code>"leave"</code>,
    <code>"remove,touches"</code> or <code>"remove,page"</code>) and to the
    structure tree (<code>"leave"</code>, <code>"remove,innermost"</code>,
    <code>"remove,containing"</code> or <code>"remove,all"</code>). Defaults:
    all <code>"leave"</code>.
    @param bookmarks bookmarks
    @param links links
    @param structure structure tree
    @throws CpdfError on error */
    public void redactSetLinkSpecs(String bookmarks, String links,
                                   String structure)
        throws CpdfError
    {
        XredactSetLinkSpecs(encodeUTF8(bookmarks), encodeUTF8(links),
                            encodeUTF8(structure));
    }

    /** Sets whether and how redacted areas are drawn: colour, whether
    outlined (with line width) rather than filled, opacity, and whether
    underneath the remaining content. Defaults: show, black, filled, opacity
    1, linewidth 1, not underneath.
    @param show show redacted areas
    @param r red component of colour, 0.0 - 1.0
    @param g green component of colour, 0.0 - 1.0
    @param b blue component of colour, 0.0 - 1.0
    @param outline outline rather than fill
    @param opacity opacity
    @param linewidth line width
    @param underneath draw underneath the remaining content
    @throws CpdfError on error */
    public native void redactSetAppearance(boolean show, double r, double g,
                                           double b, boolean outline,
                                           double opacity, double linewidth,
                                           boolean underneath)
        throws CpdfError;

    /** Redacts everything outside the shapes rather than inside. Default:
    false.
    @param invert invert
    @throws CpdfError on error */
    public native void redactSetInvert(boolean invert) throws CpdfError;

    /** Uses the appearance from redaction annotations when applying them.
    Default: false.
    @param b use the appearance from redaction annotations
    @throws CpdfError on error */
    public native void redactSetApplyAppearance(boolean b) throws CpdfError;

    /** Additionally sanitizes the document (see {@link #sanitize(Pdf)
    sanitize}) after redacting. Default: false.
    @param b sanitize
    @throws CpdfError on error */
    public native void redactSetSanitize(boolean b) throws CpdfError;

    native void XredactPages(Pdf pdf, byte[] range) throws CpdfError;

    /** Redacts the whole of each page in the range.
    @param pdf PDF document
    @param range page range
    @throws CpdfError on error */
    public void redactPages(Pdf pdf, String range) throws CpdfError
    {
        XredactPages(pdf, encodeUTF8(range));
    }

    native void XredactShape(Pdf pdf, byte[] range, byte[] rectangles)
        throws CpdfError;

    /** Redacts the given rectangles on each page in the range. Rectangles are
    as for cpdf's <code>-redact-shape</code> e.g <code>"100 100 200
    300"</code> (x y w h) or several separated by semicolons.
    @param pdf PDF document
    @param range page range
    @param rectangles rectangles
    @throws CpdfError on error */
    public void redactShape(Pdf pdf, String range, String rectangles)
        throws CpdfError
    {
        XredactShape(pdf, encodeUTF8(range), encodeUTF8(rectangles));
    }

    native void XredactApply(Pdf pdf, byte[] range) throws CpdfError;

    /** Applies the redaction annotations on pages in the range.
    @param pdf PDF document
    @param range page range
    @throws CpdfError on error */
    public void redactApply(Pdf pdf, String range) throws CpdfError
    {
        XredactApply(pdf, encodeUTF8(range));
    }

    native void XredactApplyType(Pdf pdf, byte[] range, byte[] subtype)
        throws CpdfError;

    /** Applies annotations of another subtype, e.g <code>"Square"</code> or
    <code>"Highlight"</code>, as redactions.
    @param pdf PDF document
    @param range page range
    @param subtype annotation subtype
    @throws CpdfError on error */
    public void redactApplyType(Pdf pdf, String range, String subtype)
        throws CpdfError
    {
        XredactApplyType(pdf, encodeUTF8(range), encodeUTF8(subtype));
    }

    native void XshowBoundingBoxes(Pdf pdf, byte[] range) throws CpdfError;

    /** Draws the bounding boxes of page content on pages in the range, which
    can help in choosing redaction shapes.
    @param pdf PDF document
    @param range page range
    @throws CpdfError on error */
    public void showBoundingBoxes(Pdf pdf, String range) throws CpdfError
    {
        XshowBoundingBoxes(pdf, encodeUTF8(range));
    }
}
