#include <jni.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include "cpdflibwrapper.h"

/* JNI wrappers for libcpdf. This file, jcpdfwrapper.auto.c, is the source:
 * jcpdfwrapper.c is generated from it by auto.ml, which expands each line of
 * the form __AUTO name type into the template given by the __AUTODEF of that
 * type, replacing ~ with name and # with name stripped of any leading X.
 *
 * Strings are passed in both directions as Java byte arrays holding UTF8, to
 * avoid JNI's "modified UTF-8". Functions which take or return them are
 * prefixed with X, and wrapped in Jcpdf.java by functions which encode and
 * decode.
 *
 * Buffers and arrays returned by libcpdf are copied into Java arrays, and
 * then freed with cpdf_free. Arrays of structs are returned to Java as an
 * array of columns, one Java array per field, and assembled into objects in
 * Jcpdf.java. */

/* Internal helper functions */

static jobject makePDF(JNIEnv *env, jobject jobj, int pdf)
{
    jclass class = (*env)->FindClass(env, "com/coherentpdf/Jcpdf$Pdf");
    if (class == NULL) return NULL;
    jmethodID cid = (*env)->GetMethodID(env, class, "<init>", "(Lcom/coherentpdf/Jcpdf;I)V");
    if (cid == NULL) return NULL;
    return (*env)->NewObject(env, class, cid, jobj, pdf);
}

static int getPDF(JNIEnv *env, jobject jobj, jobject opdf)
{
    jclass class = (*env)->FindClass(env, "com/coherentpdf/Jcpdf$Pdf");
    if (class == NULL) return -1;
    jfieldID fid = (*env)->GetFieldID(env, class, "pdf", "I");
    if (fid == NULL) return -1;
    return (*env)->GetIntField(env, opdf, fid);
}

/* If the last libcpdf call failed, clear the error, throw a CpdfError
 * carrying its message, and return true. The caller must then return
 * immediately. */
static int checkerror(JNIEnv *env)
{
    if (cpdf_fLastError() == 0) return 0;
    const char *s = cpdf_fLastErrorString();
    char *msg = malloc(strlen(s == NULL ? "" : s) + 1);
    strcpy(msg, s == NULL ? "" : s);
    cpdf_clearError();
    jclass cls = (*env)->FindClass(env, "com/coherentpdf/Jcpdf$CpdfError");
    if (cls != NULL) (*env)->ThrowNew(env, cls, msg);
    free(msg);
    return 1;
}

/* Copy a Java byte array holding UTF8 into a new NUL-terminated C string. Free
 * it with free(). */
static char *getString(JNIEnv *env, jbyteArray data)
{
    jsize len = (*env)->GetArrayLength(env, data);
    char *s = malloc(len + 1);
    (*env)->GetByteArrayRegion(env, data, 0, len, (jbyte *) s);
    s[len] = 0;
    return s;
}

/* Copy a Java byte array into new memory, filling in its length. Free it with
 * free(). */
static void *getData(JNIEnv *env, jbyteArray data, int *len)
{
    *len = (*env)->GetArrayLength(env, data);
    void *m = malloc(*len > 0 ? *len : 1);
    (*env)->GetByteArrayRegion(env, data, 0, *len, (jbyte *) m);
    return m;
}

/* As getData, but for data which libcpdf may keep a pointer to for as long as
 * the PDF exists, rather than copying it (drawJPEGMemory, drawPNGMemory,
 * attachFileFromMemory, attachFileToPageFromMemory). Such memory is
 * deliberately never freed. */
static void *getRetainedData(JNIEnv *env, jbyteArray data, int *len)
{
    return getData(env, data, len);
}

/* Copy an array of Java byte arrays into a new array of C strings. Free it
 * with freeStrings(). */
static char **getStrings(JNIEnv *env, jobjectArray data, int *n)
{
    *n = (*env)->GetArrayLength(env, data);
    char **strs = malloc((*n > 0 ? *n : 1) * sizeof(char *));
    for (int x = 0; x < *n; x++)
    {
        jbyteArray s = (jbyteArray) (*env)->GetObjectArrayElement(env, data, x);
        strs[x] = getString(env, s);
        (*env)->DeleteLocalRef(env, s);
    }
    return strs;
}

static void freeStrings(char **strs, int n)
{
    for (int x = 0; x < n; x++) free(strs[x]);
    free(strs);
}

/* Get the PDF numbers from an array of Pdf objects. Free it with free(). */
static int *getPDFs(JNIEnv *env, jobject jobj, jobjectArray data, int *n)
{
    *n = (*env)->GetArrayLength(env, data);
    int *pdfs = malloc((*n > 0 ? *n : 1) * sizeof(int));
    for (int x = 0; x < *n; x++)
    {
        jobject o = (*env)->GetObjectArrayElement(env, data, x);
        pdfs[x] = getPDF(env, jobj, o);
        (*env)->DeleteLocalRef(env, o);
    }
    return pdfs;
}

/* Make a Java byte array from a C string belonging to the library. */
static jbyteArray makeString(JNIEnv *env, const char *s)
{
    if (s == NULL) s = "";
    jsize len = strlen(s);
    jbyteArray b = (*env)->NewByteArray(env, len);
    if (b != NULL) (*env)->SetByteArrayRegion(env, b, 0, len, (const jbyte *) s);
    return b;
}

/* Make a Java byte array from a buffer returned by the library, which is
 * then freed. */
static jbyteArray makeBuffer(JNIEnv *env, void *data, int len)
{
    if (data == NULL) len = 0;
    jbyteArray b = (*env)->NewByteArray(env, len);
    if (b != NULL && len > 0) (*env)->SetByteArrayRegion(env, b, 0, len, (const jbyte *) data);
    cpdf_free(data);
    return b;
}

/* Make a Java array of byte arrays from an array of n C strings. */
static jobjectArray makeStrings(JNIEnv *env, char **strs, int n)
{
    jclass cls = (*env)->FindClass(env, "[B");
    jobjectArray a = (*env)->NewObjectArray(env, n, cls, NULL);
    for (int x = 0; x < n; x++)
    {
        jbyteArray s = makeString(env, strs[x]);
        (*env)->SetObjectArrayElement(env, a, x, s);
        (*env)->DeleteLocalRef(env, s);
    }
    return a;
}

/* Make a Java int array from n C ints. */
static jintArray makeInts(JNIEnv *env, const int *ints, int n)
{
    jintArray a = (*env)->NewIntArray(env, n);
    if (a != NULL && n > 0) (*env)->SetIntArrayRegion(env, a, 0, n, (const jint *) ints);
    return a;
}

/* Make a Java double array from n C doubles. */
static jdoubleArray makeDoubles(JNIEnv *env, const double *ds, int n)
{
    jdoubleArray a = (*env)->NewDoubleArray(env, n);
    if (a != NULL && n > 0) (*env)->SetDoubleArrayRegion(env, a, 0, n, ds);
    return a;
}

/* Make a Java array of Objects, the columns of an array of structs. */
static jobjectArray makeColumns(JNIEnv *env, int n)
{
    jclass cls = (*env)->FindClass(env, "java/lang/Object");
    return (*env)->NewObjectArray(env, n, cls, NULL);
}

static void setColumn(JNIEnv *env, jobjectArray cols, int i, jobject col)
{
    (*env)->SetObjectArrayElement(env, cols, i, col);
    (*env)->DeleteLocalRef(env, col);
}

/* Templates */

/* CHAPTER 0. Preliminaries */

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_startup
  (JNIEnv *env, jobject jobj)
{
    char *argv[] = {"jcpdf", NULL};
    cpdf_startup(argv);
    checkerror(env);
}

/* Called from Pdf.close(), so never throws. */
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_deletePdf
  (JNIEnv *env, jobject jobj, jint pdf)
{
    cpdf_deletePdf(pdf);
    if (cpdf_fLastError() != 0) cpdf_clearError();
}

JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_Xversion
  (JNIEnv *env, jobject jobj)
{
    char *result = cpdf_version();
    if (checkerror(env)) return NULL;
    return makeString(env, result);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_setFast
  (JNIEnv *env, jobject jobj)
{
    cpdf_setFast();
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_setSlow
  (JNIEnv *env, jobject jobj)
{
    cpdf_setSlow();
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_embedStd14
  (JNIEnv *env, jobject jobj, jboolean b)
{
    cpdf_embedStd14(b);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XembedStd14Dir
  (JNIEnv *env, jobject jobj, jbyteArray s)
{
    char *str = getString(env, s);
    cpdf_embedStd14Dir(str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_setProcessStructTrees
  (JNIEnv *env, jobject jobj, jboolean b)
{
    cpdf_setProcessStructTrees(b);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_onExit
  (JNIEnv *env, jobject jobj)
{
    cpdf_onExit();
    checkerror(env);
}

/* CHAPTER 1. Basics */

JNIEXPORT jobject JNICALL Java_com_coherentpdf_Jcpdf_XfromFile
  (JNIEnv *env, jobject jobj, jbyteArray s, jbyteArray s2)
{
    char *str = getString(env, s);
    char *str2 = getString(env, s2);
    int result = cpdf_fromFile(str, str2);
    free(str);
    free(str2);
    if (checkerror(env)) return NULL;
    return makePDF(env, jobj, result);
}
JNIEXPORT jobject JNICALL Java_com_coherentpdf_Jcpdf_XfromFileLazy
  (JNIEnv *env, jobject jobj, jbyteArray s, jbyteArray s2)
{
    char *str = getString(env, s);
    char *str2 = getString(env, s2);
    int result = cpdf_fromFileLazy(str, str2);
    free(str);
    free(str2);
    if (checkerror(env)) return NULL;
    return makePDF(env, jobj, result);
}

JNIEXPORT jobject JNICALL Java_com_coherentpdf_Jcpdf_XfromMemory
  (JNIEnv *env, jobject jobj, jbyteArray data, jbyteArray pw)
{
    int len;
    void *memory = getData(env, data, &len);
    char *str = getString(env, pw);
    int result = cpdf_fromMemory(memory, len, str);
    free(memory);
    free(str);
    if (checkerror(env)) return NULL;
    return makePDF(env, jobj, result);
}

/* cpdf_fromMemoryLazy requires that the memory remain available until the PDF
 * is finished with. We pin the Java array here, and release it in
 * fromMemoryLazyRelease. */
static void *lazymemory;

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_fromMemoryLazyRelease
  (JNIEnv *env, jobject jobj, jbyteArray data)
{
    (*env)->ReleaseByteArrayElements(env, data, lazymemory, 0);
}

JNIEXPORT jobject JNICALL Java_com_coherentpdf_Jcpdf_XfromMemoryLazy
  (JNIEnv *env, jobject jobj, jbyteArray data, jbyteArray pw)
{
    int len = (*env)->GetArrayLength(env, data);
    lazymemory = (*env)->GetByteArrayElements(env, data, 0);
    char *str = getString(env, pw);
    int result = cpdf_fromMemoryLazy(lazymemory, len, str);
    free(str);
    if (checkerror(env)) return NULL;
    return makePDF(env, jobj, result);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_replacePdf
  (JNIEnv *env, jobject jobj, jobject opdf, jobject opdf2)
{
    int pdf = getPDF(env, jobj, opdf);
    int pdf2 = getPDF(env, jobj, opdf2);
    cpdf_replacePdf(pdf, pdf2);
    checkerror(env);
}

JNIEXPORT jintArray JNICALL Java_com_coherentpdf_Jcpdf_enumeratePDFs
  (JNIEnv *env, jobject jobj)
{
    int n = 0;
    int *pdfs = cpdf_enumeratePDFs(&n);
    if (checkerror(env)) return NULL;
    jintArray result = makeInts(env, pdfs, n);
    cpdf_free(pdfs);
    return result;
}

JNIEXPORT jdouble JNICALL Java_com_coherentpdf_Jcpdf_ptOfCm
  (JNIEnv *env, jobject jobj, jdouble f)
{
    jdouble result = cpdf_ptOfCm(f);
    checkerror(env);
    return result;
}
JNIEXPORT jdouble JNICALL Java_com_coherentpdf_Jcpdf_ptOfMm
  (JNIEnv *env, jobject jobj, jdouble f)
{
    jdouble result = cpdf_ptOfMm(f);
    checkerror(env);
    return result;
}
JNIEXPORT jdouble JNICALL Java_com_coherentpdf_Jcpdf_ptOfIn
  (JNIEnv *env, jobject jobj, jdouble f)
{
    jdouble result = cpdf_ptOfIn(f);
    checkerror(env);
    return result;
}
JNIEXPORT jdouble JNICALL Java_com_coherentpdf_Jcpdf_cmOfPt
  (JNIEnv *env, jobject jobj, jdouble f)
{
    jdouble result = cpdf_cmOfPt(f);
    checkerror(env);
    return result;
}
JNIEXPORT jdouble JNICALL Java_com_coherentpdf_Jcpdf_mmOfPt
  (JNIEnv *env, jobject jobj, jdouble f)
{
    jdouble result = cpdf_mmOfPt(f);
    checkerror(env);
    return result;
}
JNIEXPORT jdouble JNICALL Java_com_coherentpdf_Jcpdf_inOfPt
  (JNIEnv *env, jobject jobj, jdouble f)
{
    jdouble result = cpdf_inOfPt(f);
    checkerror(env);
    return result;
}

JNIEXPORT jintArray JNICALL Java_com_coherentpdf_Jcpdf_XparsePagespec
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    int n = 0;
    int *pages = cpdf_parsePagespec(pdf, str, &n);
    free(str);
    if (checkerror(env)) return NULL;
    jintArray result = makeInts(env, pages, n);
    cpdf_free(pages);
    return result;
}

JNIEXPORT jboolean JNICALL Java_com_coherentpdf_Jcpdf_XvalidatePagespec
  (JNIEnv *env, jobject jobj, jbyteArray s)
{
    char *str = getString(env, s);
    int result = cpdf_validatePagespec(str);
    free(str);
    checkerror(env);
    return result != 0;
}
JNIEXPORT jint JNICALL Java_com_coherentpdf_Jcpdf_pages
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int result = cpdf_pages(pdf);
    checkerror(env);
    return result;
}
JNIEXPORT jint JNICALL Java_com_coherentpdf_Jcpdf_XpagesFast
  (JNIEnv *env, jobject jobj, jbyteArray s, jbyteArray s2)
{
    char *str = getString(env, s);
    char *str2 = getString(env, s2);
    int result = cpdf_pagesFast(str, str2);
    free(str);
    free(str2);
    checkerror(env);
    return result;
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XtoFile
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jboolean linearize, jboolean make_id)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_toFile(pdf, str, linearize, make_id);
    free(str);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XtoFileExt
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jboolean linearize, jboolean make_id, jboolean preserve_objstm, jboolean generate_objstm, jboolean compress_objstm)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_toFileExt(pdf, str, linearize, make_id, preserve_objstm, generate_objstm, compress_objstm);
    free(str);
    checkerror(env);
}

JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_toMemory
  (JNIEnv *env, jobject jobj, jobject opdf, jboolean linearize, jboolean make_id)
{
    int pdf = getPDF(env, jobj, opdf);
    int len = 0;
    void *data = cpdf_toMemory(pdf, linearize, make_id, &len);
    if (checkerror(env)) return NULL;
    return makeBuffer(env, data, len);
}

JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_toMemoryExt
  (JNIEnv *env, jobject jobj, jobject opdf, jboolean linearize, jboolean make_id, jboolean preserve_objstm, jboolean generate_objstm, jboolean compress_objstm)
{
    int pdf = getPDF(env, jobj, opdf);
    int len = 0;
    void *data = cpdf_toMemoryExt(pdf, linearize, make_id, preserve_objstm, generate_objstm, compress_objstm, &len);
    if (checkerror(env)) return NULL;
    return makeBuffer(env, data, len);
}

JNIEXPORT jint JNICALL Java_com_coherentpdf_Jcpdf_XpagesFastMemory
  (JNIEnv *env, jobject jobj, jbyteArray pw, jbyteArray data)
{
    char *str = getString(env, pw);
    int len;
    void *memory = getData(env, data, &len);
    int result = cpdf_pagesFastMemory(str, memory, len);
    free(str);
    free(memory);
    checkerror(env);
    return result;
}

JNIEXPORT jboolean JNICALL Java_com_coherentpdf_Jcpdf_isEncrypted
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int result = cpdf_isEncrypted(pdf);
    checkerror(env);
    return result != 0;
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XdecryptPdf
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_decryptPdf(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XdecryptPdfOwner
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_decryptPdfOwner(pdf, str);
    free(str);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XtoFileEncrypted
  (JNIEnv *env, jobject jobj, jobject opdf, jint encryption_method, jintArray permissions, jbyteArray ownerpw, jbyteArray userpw, jboolean linearize, jboolean makeid, jbyteArray filename)
{
    int pdf = getPDF(env, jobj, opdf);
    int nperms = (*env)->GetArrayLength(env, permissions);
    jint *perms = (*env)->GetIntArrayElements(env, permissions, 0);
    char *owner = getString(env, ownerpw);
    char *user = getString(env, userpw);
    char *file = getString(env, filename);
    cpdf_toFileEncrypted(pdf, encryption_method, (int *) perms, nperms, owner, user, linearize, makeid, file);
    (*env)->ReleaseIntArrayElements(env, permissions, perms, JNI_ABORT);
    free(owner);
    free(user);
    free(file);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XtoFileEncryptedExt
  (JNIEnv *env, jobject jobj, jobject opdf, jint encryption_method, jintArray permissions, jbyteArray ownerpw, jbyteArray userpw, jboolean linearize, jboolean makeid, jboolean preserve_objstm, jboolean generate_objstm, jboolean compress_objstm, jbyteArray filename)
{
    int pdf = getPDF(env, jobj, opdf);
    int nperms = (*env)->GetArrayLength(env, permissions);
    jint *perms = (*env)->GetIntArrayElements(env, permissions, 0);
    char *owner = getString(env, ownerpw);
    char *user = getString(env, userpw);
    char *file = getString(env, filename);
    cpdf_toFileEncryptedExt(pdf, encryption_method, (int *) perms, nperms, owner, user, linearize, makeid, preserve_objstm, generate_objstm, compress_objstm, file);
    (*env)->ReleaseIntArrayElements(env, permissions, perms, JNI_ABORT);
    free(owner);
    free(user);
    free(file);
    checkerror(env);
}

JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_XtoMemoryEncrypted
  (JNIEnv *env, jobject jobj, jobject opdf, jint encryption_method, jintArray permissions, jbyteArray ownerpw, jbyteArray userpw, jboolean linearize, jboolean makeid)
{
    int pdf = getPDF(env, jobj, opdf);
    int nperms = (*env)->GetArrayLength(env, permissions);
    jint *perms = (*env)->GetIntArrayElements(env, permissions, 0);
    char *owner = getString(env, ownerpw);
    char *user = getString(env, userpw);
    int len = 0;
    void *data = cpdf_toMemoryEncrypted(pdf, encryption_method, (int *) perms, nperms, owner, user, linearize, makeid, &len);
    (*env)->ReleaseIntArrayElements(env, permissions, perms, JNI_ABORT);
    free(owner);
    free(user);
    if (checkerror(env)) return NULL;
    return makeBuffer(env, data, len);
}

JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_XtoMemoryEncryptedExt
  (JNIEnv *env, jobject jobj, jobject opdf, jint encryption_method, jintArray permissions, jbyteArray ownerpw, jbyteArray userpw, jboolean linearize, jboolean makeid, jboolean preserve_objstm, jboolean generate_objstm, jboolean compress_objstm)
{
    int pdf = getPDF(env, jobj, opdf);
    int nperms = (*env)->GetArrayLength(env, permissions);
    jint *perms = (*env)->GetIntArrayElements(env, permissions, 0);
    char *owner = getString(env, ownerpw);
    char *user = getString(env, userpw);
    int len = 0;
    void *data = cpdf_toMemoryEncryptedExt(pdf, encryption_method, (int *) perms, nperms, owner, user, linearize, makeid, preserve_objstm, generate_objstm, compress_objstm, &len);
    (*env)->ReleaseIntArrayElements(env, permissions, perms, JNI_ABORT);
    free(owner);
    free(user);
    if (checkerror(env)) return NULL;
    return makeBuffer(env, data, len);
}

JNIEXPORT jboolean JNICALL Java_com_coherentpdf_Jcpdf_hasPermission
  (JNIEnv *env, jobject jobj, jobject opdf, jint permission)
{
    int pdf = getPDF(env, jobj, opdf);
    int result = cpdf_hasPermission(pdf, permission);
    checkerror(env);
    return result != 0;
}

JNIEXPORT jint JNICALL Java_com_coherentpdf_Jcpdf_encryptionKind
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int result = cpdf_encryptionKind(pdf);
    checkerror(env);
    return result;
}
JNIEXPORT jint JNICALL Java_com_coherentpdf_Jcpdf_XnumberRevisions
  (JNIEnv *env, jobject jobj, jbyteArray s)
{
    char *str = getString(env, s);
    int result = cpdf_numberRevisions(str);
    free(str);
    checkerror(env);
    return result;
}

JNIEXPORT jobject JNICALL Java_com_coherentpdf_Jcpdf_XfromFileRevision
  (JNIEnv *env, jobject jobj, jbyteArray s, jbyteArray pw, jint revision)
{
    char *str = getString(env, s);
    char *str2 = getString(env, pw);
    int result = cpdf_fromFileRevision(str, str2, revision);
    free(str);
    free(str2);
    if (checkerror(env)) return NULL;
    return makePDF(env, jobj, result);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XsetToolPath
  (JNIEnv *env, jobject jobj, jbyteArray s, jbyteArray s2)
{
    char *str = getString(env, s);
    char *str2 = getString(env, s2);
    cpdf_setToolPath(str, str2);
    free(str);
    free(str2);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XloadFont
  (JNIEnv *env, jobject jobj, jbyteArray s, jbyteArray s2)
{
    char *str = getString(env, s);
    char *str2 = getString(env, s2);
    cpdf_loadFont(str, str2);
    free(str);
    free(str2);
    checkerror(env);
}

/* CHAPTER 2. Merging and Splitting */

JNIEXPORT jobject JNICALL Java_com_coherentpdf_Jcpdf_mergeSimple
  (JNIEnv *env, jobject jobj, jobjectArray opdfs)
{
    int n;
    int *pdfs = getPDFs(env, jobj, opdfs, &n);
    int result = cpdf_mergeSimple(pdfs, n);
    free(pdfs);
    if (checkerror(env)) return NULL;
    return makePDF(env, jobj, result);
}

JNIEXPORT jobject JNICALL Java_com_coherentpdf_Jcpdf_merge
  (JNIEnv *env, jobject jobj, jobjectArray opdfs, jboolean retain_numbering, jboolean remove_duplicate_fonts)
{
    int n;
    int *pdfs = getPDFs(env, jobj, opdfs, &n);
    int result = cpdf_merge(pdfs, n, retain_numbering, remove_duplicate_fonts);
    free(pdfs);
    if (checkerror(env)) return NULL;
    return makePDF(env, jobj, result);
}

JNIEXPORT jobject JNICALL Java_com_coherentpdf_Jcpdf_XmergeSame
  (JNIEnv *env, jobject jobj, jobjectArray opdfs, jboolean retain_numbering, jboolean remove_duplicate_fonts, jobjectArray oranges)
{
    int n, nranges;
    int *pdfs = getPDFs(env, jobj, opdfs, &n);
    char **ranges = getStrings(env, oranges, &nranges);
    int result = -1;
    if (nranges != n)
    {
        free(pdfs);
        freeStrings(ranges, nranges);
        jclass cls = (*env)->FindClass(env, "com/coherentpdf/Jcpdf$CpdfError");
        if (cls != NULL) (*env)->ThrowNew(env, cls, "mergeSame: there must be one range for each PDF");
        return NULL;
    }
    result = cpdf_mergeSame(pdfs, n, retain_numbering, remove_duplicate_fonts, (const char **) ranges);
    free(pdfs);
    freeStrings(ranges, nranges);
    if (checkerror(env)) return NULL;
    return makePDF(env, jobj, result);
}

JNIEXPORT jobject JNICALL Java_com_coherentpdf_Jcpdf_XselectPages
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    int result = cpdf_selectPages(pdf, str);
    free(str);
    if (checkerror(env)) return NULL;
    return makePDF(env, jobj, result);
}

JNIEXPORT jobjectArray JNICALL Java_com_coherentpdf_Jcpdf_splitOnBookmarks
  (JNIEnv *env, jobject jobj, jobject opdf, jint level)
{
    int pdf = getPDF(env, jobj, opdf);
    int n = 0;
    int *pdfs = cpdf_splitOnBookmarks(pdf, level, &n);
    if (checkerror(env)) return NULL;
    jclass cls = (*env)->FindClass(env, "com/coherentpdf/Jcpdf$Pdf");
    jobjectArray result = (*env)->NewObjectArray(env, n, cls, NULL);
    for (int x = 0; x < n; x++)
    {
        jobject o = makePDF(env, jobj, pdfs[x]);
        (*env)->SetObjectArrayElement(env, result, x, o);
        (*env)->DeleteLocalRef(env, o);
    }
    cpdf_free(pdfs);
    return result;
}

/* CHAPTER 3. Pages */

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XscalePages
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jdouble a, jdouble b)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_scalePages(pdf, str, a, b);
    free(str);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XscaleToFit
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray r, jdouble w, jdouble h, jdouble scale, jint rotate)
{
    int pdf = getPDF(env, jobj, opdf);
    char *range = getString(env, r);
    cpdf_scaleToFit(pdf, range, w, h, scale, rotate);
    free(range);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XscaleToFitPaper
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray r, jint papersize, jdouble scale, jint rotate)
{
    int pdf = getPDF(env, jobj, opdf);
    char *range = getString(env, r);
    cpdf_scaleToFitPaper(pdf, range, papersize, scale, rotate);
    free(range);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XscaleContents
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray r, jint anchor, jdouble p1, jdouble p2, jdouble scale)
{
    int pdf = getPDF(env, jobj, opdf);
    char *range = getString(env, r);
    struct cpdf_position p = {.cpdf_anchor = anchor, .cpdf_coord1 = p1, .cpdf_coord2 = p2};
    cpdf_scaleContents(pdf, range, p, scale);
    free(range);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XshiftContents
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jdouble a, jdouble b)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_shiftContents(pdf, str, a, b);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XshiftBoxes
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jdouble a, jdouble b)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_shiftBoxes(pdf, str, a, b);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_Xrotate
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jint i)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_rotate(pdf, str, i);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XrotateBy
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jint i)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_rotateBy(pdf, str, i);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XrotateContents
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jdouble d)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_rotateContents(pdf, str, d);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_Xupright
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_upright(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XhFlip
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_hFlip(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XvFlip
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_vFlip(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_Xcrop
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jdouble a, jdouble b, jdouble c, jdouble d)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_crop(pdf, str, a, b, c, d);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XremoveCrop
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_removeCrop(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XremoveTrim
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_removeTrim(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XremoveArt
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_removeArt(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XremoveBleed
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_removeBleed(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XtrimMarks
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_trimMarks(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XshowBoxes
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_showBoxes(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XhardBox
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jbyteArray s2)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    char *str2 = getString(env, s2);
    cpdf_hardBox(pdf, str, str2);
    free(str);
    free(str2);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XcopyBox
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray r, jbyteArray f, jbyteArray t, jboolean mediabox_if_missing)
{
    int pdf = getPDF(env, jobj, opdf);
    char *range = getString(env, r);
    char *from = getString(env, f);
    char *to = getString(env, t);
    cpdf_copyBox(pdf, range, from, to, mediabox_if_missing);
    free(range);
    free(from);
    free(to);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XcenterToFit
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jdouble a, jdouble b)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_centerToFit(pdf, str, a, b);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XcenterToFitPaper
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jint i)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_centerToFitPaper(pdf, str, i);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_Xstretch
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jdouble a, jdouble b)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_stretch(pdf, str, a, b);
    free(str);
    checkerror(env);
}

/* CHAPTER 5. Compression */

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_compress
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_compress(pdf);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_decompress
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_decompress(pdf);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_squeezeInMemory
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_squeezeInMemory(pdf);
    checkerror(env);
}

/* CHAPTER 6. Bookmarks */

/* Returns columns: int[] level, int[] page, byte[][] text, int[] open. */
JNIEXPORT jobjectArray JNICALL Java_com_coherentpdf_Jcpdf_XgetBookmarks
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int n = 0;
    struct cpdf_bookmark *marks = cpdf_getBookmarks(pdf, &n);
    if (checkerror(env)) return NULL;
    int *levels = malloc((n + 1) * sizeof(int));
    int *pages = malloc((n + 1) * sizeof(int));
    int *opens = malloc((n + 1) * sizeof(int));
    char **texts = malloc((n + 1) * sizeof(char *));
    for (int x = 0; x < n; x++)
    {
        levels[x] = marks[x].level;
        pages[x] = marks[x].page;
        texts[x] = marks[x].text;
        opens[x] = marks[x].open;
    }
    jobjectArray cols = makeColumns(env, 4);
    setColumn(env, cols, 0, makeInts(env, levels, n));
    setColumn(env, cols, 1, makeInts(env, pages, n));
    setColumn(env, cols, 2, makeStrings(env, texts, n));
    setColumn(env, cols, 3, makeInts(env, opens, n));
    free(levels);
    free(pages);
    free(opens);
    free(texts);
    cpdf_free(marks);
    return cols;
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XsetBookmarks
  (JNIEnv *env, jobject jobj, jobject opdf, jintArray levels, jintArray pages, jobjectArray texts, jbooleanArray opens)
{
    int pdf = getPDF(env, jobj, opdf);
    int n;
    char **strs = getStrings(env, texts, &n);
    jint *ls = (*env)->GetIntArrayElements(env, levels, 0);
    jint *ps = (*env)->GetIntArrayElements(env, pages, 0);
    jboolean *os = (*env)->GetBooleanArrayElements(env, opens, 0);
    struct cpdf_bookmark *marks = malloc((n + 1) * sizeof(struct cpdf_bookmark));
    for (int x = 0; x < n; x++)
    {
        marks[x].level = ls[x];
        marks[x].page = ps[x];
        marks[x].text = strs[x];
        marks[x].open = os[x];
    }
    cpdf_setBookmarks(pdf, marks, n);
    (*env)->ReleaseIntArrayElements(env, levels, ls, JNI_ABORT);
    (*env)->ReleaseIntArrayElements(env, pages, ps, JNI_ABORT);
    (*env)->ReleaseBooleanArrayElements(env, opens, os, JNI_ABORT);
    free(marks);
    freeStrings(strs, n);
    checkerror(env);
}

JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_getBookmarksJSON
  (JNIEnv *env, jobject jobj, jobject opdf, jboolean b)
{
    int pdf = getPDF(env, jobj, opdf);
    int len = 0;
    void *data = cpdf_getBookmarksJSON(pdf, b, &len);
    if (checkerror(env)) return NULL;
    return makeBuffer(env, data, len);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_setBookmarksJSON
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray data)
{
    int pdf = getPDF(env, jobj, opdf);
    int len;
    void *memory = getData(env, data, &len);
    cpdf_setBookmarksJSON(pdf, memory, len);
    free(memory);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_bookmarksOpenToLevel
  (JNIEnv *env, jobject jobj, jobject opdf, jint i)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_bookmarksOpenToLevel(pdf, i);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XtableOfContents
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray f, jdouble fontsize, jbyteArray t, jboolean bookmark, jboolean dotleader)
{
    int pdf = getPDF(env, jobj, opdf);
    char *font = getString(env, f);
    char *title = getString(env, t);
    cpdf_tableOfContents(pdf, font, fontsize, title, bookmark, dotleader);
    free(font);
    free(title);
    checkerror(env);
}

/* CHAPTER 7. Presentations */

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_Xpresentation
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray r, jbyteArray t, jdouble duration, jboolean horizontal, jboolean inward, jint direction, jdouble effect_duration)
{
    int pdf = getPDF(env, jobj, opdf);
    char *range = getString(env, r);
    char *transition = getString(env, t);
    cpdf_presentation(pdf, range, transition, duration, horizontal, inward, direction, effect_duration);
    free(range);
    free(transition);
    checkerror(env);
}

/* CHAPTER 8. Logos, Watermarks and Stamps */

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XstampOn
  (JNIEnv *env, jobject jobj, jobject opdf, jobject opdf2, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    int pdf2 = getPDF(env, jobj, opdf2);
    char *str = getString(env, s);
    cpdf_stampOn(pdf, pdf2, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XstampUnder
  (JNIEnv *env, jobject jobj, jobject opdf, jobject opdf2, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    int pdf2 = getPDF(env, jobj, opdf2);
    char *str = getString(env, s);
    cpdf_stampUnder(pdf, pdf2, str);
    free(str);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XstampExtended
  (JNIEnv *env, jobject jobj, jobject opdf, jobject opdf2, jbyteArray r, jboolean isover, jboolean scale_stamp_to_fit, jint anchor, jdouble p1, jdouble p2, jbyteArray b)
{
    int pdf = getPDF(env, jobj, opdf);
    int pdf2 = getPDF(env, jobj, opdf2);
    char *range = getString(env, r);
    char *box = getString(env, b);
    struct cpdf_position p = {.cpdf_anchor = anchor, .cpdf_coord1 = p1, .cpdf_coord2 = p2};
    cpdf_stampExtended(pdf, pdf2, range, isover, scale_stamp_to_fit, p, box);
    free(range);
    free(box);
    checkerror(env);
}

JNIEXPORT jobject JNICALL Java_com_coherentpdf_Jcpdf_combinePages
  (JNIEnv *env, jobject jobj, jobject ounder, jobject oover, jboolean scale_to_fit, jboolean underneath)
{
    int under = getPDF(env, jobj, ounder);
    int over = getPDF(env, jobj, oover);
    int result = cpdf_combinePages(under, over, scale_to_fit, underneath);
    if (checkerror(env)) return NULL;
    return makePDF(env, jobj, result);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XaddText
  (JNIEnv *env, jobject jobj, jboolean metrics, jobject opdf, jbyteArray r, jbyteArray t, jint anchor, jdouble p1, jdouble p2, jdouble linespacing, jint bates, jint batespad, jbyteArray f, jdouble fontsize, jdouble red, jdouble green, jdouble blue, jboolean underneath, jbyteArray b, jboolean outline, jdouble opacity, jint justification, jboolean midline, jboolean topline, jint rotation, jboolean urlborder, jbyteArray fn, jdouble linewidth)
{
    int pdf = getPDF(env, jobj, opdf);
    char *range = getString(env, r);
    char *text = getString(env, t);
    char *font = getString(env, f);
    char *box = getString(env, b);
    char *filename = getString(env, fn);
    struct cpdf_position p = {.cpdf_anchor = anchor, .cpdf_coord1 = p1, .cpdf_coord2 = p2};
    cpdf_addText(metrics, pdf, range, text, p, linespacing, bates, batespad, font, fontsize, red, green, blue, underneath, box, outline, opacity, justification, midline, topline, rotation, urlborder, filename, linewidth);
    free(range);
    free(text);
    free(font);
    free(box);
    free(filename);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XaddRectangle
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray r, jdouble w, jdouble h, jint anchor, jdouble p1, jdouble p2, jdouble red, jdouble green, jdouble blue, jboolean outline, jdouble linewidth, jdouble opacity, jbyteArray b, jboolean underneath)
{
    int pdf = getPDF(env, jobj, opdf);
    char *range = getString(env, r);
    char *box = getString(env, b);
    struct cpdf_position p = {.cpdf_anchor = anchor, .cpdf_coord1 = p1, .cpdf_coord2 = p2};
    cpdf_addRectangle(pdf, range, w, h, p, red, green, blue, outline, linewidth, opacity, box, underneath);
    free(range);
    free(box);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XaddTextSimple
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray r, jbyteArray t, jint anchor, jdouble p1, jdouble p2, jbyteArray f, jdouble fontsize)
{
    int pdf = getPDF(env, jobj, opdf);
    char *range = getString(env, r);
    char *text = getString(env, t);
    char *font = getString(env, f);
    struct cpdf_position p = {.cpdf_anchor = anchor, .cpdf_coord1 = p1, .cpdf_coord2 = p2};
    cpdf_addTextSimple(pdf, range, text, p, font, fontsize);
    free(range);
    free(text);
    free(font);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XremoveText
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_removeText(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT jint JNICALL Java_com_coherentpdf_Jcpdf_XtextWidth
  (JNIEnv *env, jobject jobj, jbyteArray s, jbyteArray s2)
{
    char *str = getString(env, s);
    char *str2 = getString(env, s2);
    int result = cpdf_textWidth(str, str2);
    free(str);
    free(str2);
    checkerror(env);
    return result;
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XaddContent
  (JNIEnv *env, jobject jobj, jbyteArray c, jboolean before, jobject opdf, jbyteArray r)
{
    int pdf = getPDF(env, jobj, opdf);
    char *content = getString(env, c);
    char *range = getString(env, r);
    cpdf_addContent(content, before, pdf, range);
    free(content);
    free(range);
    checkerror(env);
}

JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_XstampAsXObject
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray r, jobject ostamp)
{
    int pdf = getPDF(env, jobj, opdf);
    int stamp = getPDF(env, jobj, ostamp);
    char *range = getString(env, r);
    char *result = cpdf_stampAsXObject(pdf, range, stamp);
    free(range);
    if (checkerror(env)) return NULL;
    return makeString(env, result);
}

/* CHAPTER 9. Multipage facilities */

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XpadBefore
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_padBefore(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XpadAfter
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_padAfter(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_padEvery
  (JNIEnv *env, jobject jobj, jobject opdf, jint i)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_padEvery(pdf, i);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_padMultiple
  (JNIEnv *env, jobject jobj, jobject opdf, jint i)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_padMultiple(pdf, i);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_padMultipleBefore
  (JNIEnv *env, jobject jobj, jobject opdf, jint i)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_padMultipleBefore(pdf, i);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_impose
  (JNIEnv *env, jobject jobj, jobject opdf, jdouble x, jdouble y, jboolean fit, jboolean columns, jboolean rtl, jboolean btt, jboolean center, jdouble margin, jdouble spacing, jdouble linewidth)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_impose(pdf, x, y, fit, columns, rtl, btt, center, margin, spacing, linewidth);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_Xchop
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray r, jint x, jint y, jboolean columns, jboolean rtl, jboolean btt)
{
    int pdf = getPDF(env, jobj, opdf);
    char *range = getString(env, r);
    cpdf_chop(pdf, range, x, y, columns, rtl, btt);
    free(range);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XchopH
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jboolean b, jdouble d)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_chopH(pdf, str, b, d);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XchopV
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jboolean b, jdouble d)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_chopV(pdf, str, b, d);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_twoUp
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_twoUp(pdf);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_twoUpStack
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_twoUpStack(pdf);
    checkerror(env);
}

/* CHAPTER 10. Annotations */

JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_XannotationsJSON
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray r, jbyteArray s, jbyteArray sno)
{
    int pdf = getPDF(env, jobj, opdf);
    char *range = getString(env, r);
    char *subtypes = getString(env, s);
    char *subtypes_no = getString(env, sno);
    int len = 0;
    void *data = cpdf_annotationsJSON(pdf, range, subtypes, subtypes_no, &len);
    free(range);
    free(subtypes);
    free(subtypes_no);
    if (checkerror(env)) return NULL;
    return makeBuffer(env, data, len);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XremoveAnnotations
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jbyteArray s2, jbyteArray s3)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    char *str2 = getString(env, s2);
    char *str3 = getString(env, s3);
    cpdf_removeAnnotations(pdf, str, str2, str3);
    free(str);
    free(str2);
    free(str3);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_setAnnotationsJSON
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray data)
{
    int pdf = getPDF(env, jobj, opdf);
    int len;
    void *memory = getData(env, data, &len);
    cpdf_setAnnotationsJSON(pdf, memory, len);
    free(memory);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XflattenAnnotations
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jbyteArray s2, jbyteArray s3)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    char *str2 = getString(env, s2);
    char *str3 = getString(env, s3);
    cpdf_flattenAnnotations(pdf, str, str2, str3);
    free(str);
    free(str2);
    free(str3);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XcopyAnnotations
  (JNIEnv *env, jobject jobj, jobject opdf, jobject opdf2, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    int pdf2 = getPDF(env, jobj, opdf2);
    char *str = getString(env, s);
    cpdf_copyAnnotations(pdf, pdf2, str);
    free(str);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XaddRedactionAnnotation
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray r, jdouble minx, jdouble miny, jdouble maxx, jdouble maxy, jbyteArray t, jbyteArray f, jdouble fontsize)
{
    int pdf = getPDF(env, jobj, opdf);
    char *range = getString(env, r);
    char *text = getString(env, t);
    char *font = getString(env, f);
    cpdf_addRedactionAnnotation(pdf, range, minx, miny, maxx, maxy, text, font, fontsize);
    free(range);
    free(text);
    free(font);
    checkerror(env);
}

/* CHAPTER 11. Document Information and Metadata */

JNIEXPORT jboolean JNICALL Java_com_coherentpdf_Jcpdf_XisLinearized
  (JNIEnv *env, jobject jobj, jbyteArray s)
{
    char *str = getString(env, s);
    int result = cpdf_isLinearized(str);
    free(str);
    checkerror(env);
    return result != 0;
}
JNIEXPORT jboolean JNICALL Java_com_coherentpdf_Jcpdf_hasObjectStreams
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int result = cpdf_hasObjectStreams(pdf);
    checkerror(env);
    return result != 0;
}
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_Xid1
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    char *result = cpdf_id1(pdf);
    if (checkerror(env)) return NULL;
    return makeString(env, result);
}
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_Xid2
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    char *result = cpdf_id2(pdf);
    if (checkerror(env)) return NULL;
    return makeString(env, result);
}
JNIEXPORT jboolean JNICALL Java_com_coherentpdf_Jcpdf_hasAcroForm
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int result = cpdf_hasAcroForm(pdf);
    checkerror(env);
    return result != 0;
}
JNIEXPORT jobjectArray JNICALL Java_com_coherentpdf_Jcpdf_XgetSubformats
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int n = 0;
    char **strs = cpdf_getSubformats(pdf, &n);
    if (checkerror(env)) return NULL;
    jobjectArray result = makeStrings(env, strs, n);
    cpdf_free(strs);
    return result;
}
JNIEXPORT jint JNICALL Java_com_coherentpdf_Jcpdf_getVersion
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int result = cpdf_getVersion(pdf);
    checkerror(env);
    return result;
}
JNIEXPORT jint JNICALL Java_com_coherentpdf_Jcpdf_getMajorVersion
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int result = cpdf_getMajorVersion(pdf);
    checkerror(env);
    return result;
}
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_XgetTitle
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    char *result = cpdf_getTitle(pdf);
    if (checkerror(env)) return NULL;
    return makeString(env, result);
}
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_XgetAuthor
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    char *result = cpdf_getAuthor(pdf);
    if (checkerror(env)) return NULL;
    return makeString(env, result);
}
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_XgetSubject
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    char *result = cpdf_getSubject(pdf);
    if (checkerror(env)) return NULL;
    return makeString(env, result);
}
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_XgetKeywords
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    char *result = cpdf_getKeywords(pdf);
    if (checkerror(env)) return NULL;
    return makeString(env, result);
}
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_XgetCreator
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    char *result = cpdf_getCreator(pdf);
    if (checkerror(env)) return NULL;
    return makeString(env, result);
}
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_XgetProducer
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    char *result = cpdf_getProducer(pdf);
    if (checkerror(env)) return NULL;
    return makeString(env, result);
}
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_XgetCreationDate
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    char *result = cpdf_getCreationDate(pdf);
    if (checkerror(env)) return NULL;
    return makeString(env, result);
}
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_XgetModificationDate
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    char *result = cpdf_getModificationDate(pdf);
    if (checkerror(env)) return NULL;
    return makeString(env, result);
}
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_XgetTitleXMP
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    char *result = cpdf_getTitleXMP(pdf);
    if (checkerror(env)) return NULL;
    return makeString(env, result);
}
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_XgetAuthorXMP
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    char *result = cpdf_getAuthorXMP(pdf);
    if (checkerror(env)) return NULL;
    return makeString(env, result);
}
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_XgetSubjectXMP
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    char *result = cpdf_getSubjectXMP(pdf);
    if (checkerror(env)) return NULL;
    return makeString(env, result);
}
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_XgetKeywordsXMP
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    char *result = cpdf_getKeywordsXMP(pdf);
    if (checkerror(env)) return NULL;
    return makeString(env, result);
}
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_XgetCreatorXMP
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    char *result = cpdf_getCreatorXMP(pdf);
    if (checkerror(env)) return NULL;
    return makeString(env, result);
}
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_XgetProducerXMP
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    char *result = cpdf_getProducerXMP(pdf);
    if (checkerror(env)) return NULL;
    return makeString(env, result);
}
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_XgetCreationDateXMP
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    char *result = cpdf_getCreationDateXMP(pdf);
    if (checkerror(env)) return NULL;
    return makeString(env, result);
}
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_XgetModificationDateXMP
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    char *result = cpdf_getModificationDateXMP(pdf);
    if (checkerror(env)) return NULL;
    return makeString(env, result);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XsetTitle
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_setTitle(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XsetAuthor
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_setAuthor(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XsetSubject
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_setSubject(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XsetKeywords
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_setKeywords(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XsetCreator
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_setCreator(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XsetProducer
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_setProducer(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XsetCreationDate
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_setCreationDate(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XsetModificationDate
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_setModificationDate(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XsetTitleXMP
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_setTitleXMP(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XsetAuthorXMP
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_setAuthorXMP(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XsetSubjectXMP
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_setSubjectXMP(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XsetKeywordsXMP
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_setKeywordsXMP(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XsetCreatorXMP
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_setCreatorXMP(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XsetProducerXMP
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_setProducerXMP(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XsetCreationDateXMP
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_setCreationDateXMP(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XsetModificationDateXMP
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_setModificationDateXMP(pdf, str);
    free(str);
    checkerror(env);
}

JNIEXPORT jintArray JNICALL Java_com_coherentpdf_Jcpdf_XgetDateComponents
  (JNIEnv *env, jobject jobj, jbyteArray s)
{
    char *str = getString(env, s);
    int c[8] = {0, 0, 0, 0, 0, 0, 0, 0};
    cpdf_getDateComponents(str, &c[0], &c[1], &c[2], &c[3], &c[4], &c[5], &c[6], &c[7]);
    free(str);
    if (checkerror(env)) return NULL;
    return makeInts(env, c, 8);
}

JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_XdateStringOfComponents
  (JNIEnv *env, jobject jobj, jint year, jint month, jint day, jint hour, jint minute, jint second, jint hour_offset, jint minute_offset)
{
    char *result = cpdf_dateStringOfComponents(year, month, day, hour, minute, second, hour_offset, minute_offset);
    if (checkerror(env)) return NULL;
    return makeString(env, result);
}

JNIEXPORT jint JNICALL Java_com_coherentpdf_Jcpdf_getPageRotation
  (JNIEnv *env, jobject jobj, jobject opdf, jint i)
{
    int pdf = getPDF(env, jobj, opdf);
    int result = cpdf_getPageRotation(pdf, i);
    checkerror(env);
    return result;
}
JNIEXPORT jint JNICALL Java_com_coherentpdf_Jcpdf_numAnnots
  (JNIEnv *env, jobject jobj, jobject opdf, jint i)
{
    int pdf = getPDF(env, jobj, opdf);
    int result = cpdf_numAnnots(pdf, i);
    checkerror(env);
    return result;
}

JNIEXPORT jboolean JNICALL Java_com_coherentpdf_Jcpdf_XhasBox
  (JNIEnv *env, jobject jobj, jobject opdf, jint pagenumber, jbyteArray b)
{
    int pdf = getPDF(env, jobj, opdf);
    char *box = getString(env, b);
    int result = cpdf_hasBox(pdf, pagenumber, box);
    free(box);
    checkerror(env);
    return result != 0;
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_getMediaBox
  (JNIEnv *env, jobject jobj, jobject opdf, jint pagenumber, jdoubleArray data)
{
    int pdf = getPDF(env, jobj, opdf);
    double r[4] = {0.0, 0.0, 0.0, 0.0};
    cpdf_getMediaBox(pdf, pagenumber, &r[0], &r[1], &r[2], &r[3]);
    if (checkerror(env)) return;
    (*env)->SetDoubleArrayRegion(env, data, 0, 4, r);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_getCropBox
  (JNIEnv *env, jobject jobj, jobject opdf, jint pagenumber, jdoubleArray data)
{
    int pdf = getPDF(env, jobj, opdf);
    double r[4] = {0.0, 0.0, 0.0, 0.0};
    cpdf_getCropBox(pdf, pagenumber, &r[0], &r[1], &r[2], &r[3]);
    if (checkerror(env)) return;
    (*env)->SetDoubleArrayRegion(env, data, 0, 4, r);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_getTrimBox
  (JNIEnv *env, jobject jobj, jobject opdf, jint pagenumber, jdoubleArray data)
{
    int pdf = getPDF(env, jobj, opdf);
    double r[4] = {0.0, 0.0, 0.0, 0.0};
    cpdf_getTrimBox(pdf, pagenumber, &r[0], &r[1], &r[2], &r[3]);
    if (checkerror(env)) return;
    (*env)->SetDoubleArrayRegion(env, data, 0, 4, r);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_getArtBox
  (JNIEnv *env, jobject jobj, jobject opdf, jint pagenumber, jdoubleArray data)
{
    int pdf = getPDF(env, jobj, opdf);
    double r[4] = {0.0, 0.0, 0.0, 0.0};
    cpdf_getArtBox(pdf, pagenumber, &r[0], &r[1], &r[2], &r[3]);
    if (checkerror(env)) return;
    (*env)->SetDoubleArrayRegion(env, data, 0, 4, r);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_getBleedBox
  (JNIEnv *env, jobject jobj, jobject opdf, jint pagenumber, jdoubleArray data)
{
    int pdf = getPDF(env, jobj, opdf);
    double r[4] = {0.0, 0.0, 0.0, 0.0};
    cpdf_getBleedBox(pdf, pagenumber, &r[0], &r[1], &r[2], &r[3]);
    if (checkerror(env)) return;
    (*env)->SetDoubleArrayRegion(env, data, 0, 4, r);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XsetMediabox
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jdouble a, jdouble b, jdouble c, jdouble d)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_setMediabox(pdf, str, a, b, c, d);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XsetCropBox
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jdouble a, jdouble b, jdouble c, jdouble d)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_setCropBox(pdf, str, a, b, c, d);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XsetTrimBox
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jdouble a, jdouble b, jdouble c, jdouble d)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_setTrimBox(pdf, str, a, b, c, d);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XsetArtBox
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jdouble a, jdouble b, jdouble c, jdouble d)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_setArtBox(pdf, str, a, b, c, d);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XsetBleedBox
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jdouble a, jdouble b, jdouble c, jdouble d)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_setBleedBox(pdf, str, a, b, c, d);
    free(str);
    checkerror(env);
}
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_pageInfoJSON
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int len = 0;
    void *data = cpdf_pageInfoJSON(pdf, &len);
    if (checkerror(env)) return NULL;
    return makeBuffer(env, data, len);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_markTrapped
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_markTrapped(pdf);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_markUntrapped
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_markUntrapped(pdf);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_markTrappedXMP
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_markTrappedXMP(pdf);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_markUntrappedXMP
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_markUntrappedXMP(pdf);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_setPageLayout
  (JNIEnv *env, jobject jobj, jobject opdf, jint i)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_setPageLayout(pdf, i);
    checkerror(env);
}
JNIEXPORT jint JNICALL Java_com_coherentpdf_Jcpdf_getPageLayout
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int result = cpdf_getPageLayout(pdf);
    checkerror(env);
    return result;
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_setPageMode
  (JNIEnv *env, jobject jobj, jobject opdf, jint i)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_setPageMode(pdf, i);
    checkerror(env);
}
JNIEXPORT jint JNICALL Java_com_coherentpdf_Jcpdf_getPageMode
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int result = cpdf_getPageMode(pdf);
    checkerror(env);
    return result;
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_hideToolbar
  (JNIEnv *env, jobject jobj, jobject opdf, jboolean b)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_hideToolbar(pdf, b);
    checkerror(env);
}
JNIEXPORT jboolean JNICALL Java_com_coherentpdf_Jcpdf_getHideToolbar
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int result = cpdf_getHideToolbar(pdf);
    checkerror(env);
    return result != 0;
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_hideMenubar
  (JNIEnv *env, jobject jobj, jobject opdf, jboolean b)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_hideMenubar(pdf, b);
    checkerror(env);
}
JNIEXPORT jboolean JNICALL Java_com_coherentpdf_Jcpdf_getHideMenubar
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int result = cpdf_getHideMenubar(pdf);
    checkerror(env);
    return result != 0;
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_hideWindowUi
  (JNIEnv *env, jobject jobj, jobject opdf, jboolean b)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_hideWindowUi(pdf, b);
    checkerror(env);
}
JNIEXPORT jboolean JNICALL Java_com_coherentpdf_Jcpdf_getHideWindowUi
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int result = cpdf_getHideWindowUi(pdf);
    checkerror(env);
    return result != 0;
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_fitWindow
  (JNIEnv *env, jobject jobj, jobject opdf, jboolean b)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_fitWindow(pdf, b);
    checkerror(env);
}
JNIEXPORT jboolean JNICALL Java_com_coherentpdf_Jcpdf_getFitWindow
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int result = cpdf_getFitWindow(pdf);
    checkerror(env);
    return result != 0;
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_centerWindow
  (JNIEnv *env, jobject jobj, jobject opdf, jboolean b)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_centerWindow(pdf, b);
    checkerror(env);
}
JNIEXPORT jboolean JNICALL Java_com_coherentpdf_Jcpdf_getCenterWindow
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int result = cpdf_getCenterWindow(pdf);
    checkerror(env);
    return result != 0;
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_displayDocTitle
  (JNIEnv *env, jobject jobj, jobject opdf, jboolean b)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_displayDocTitle(pdf, b);
    checkerror(env);
}
JNIEXPORT jboolean JNICALL Java_com_coherentpdf_Jcpdf_getDisplayDocTitle
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int result = cpdf_getDisplayDocTitle(pdf);
    checkerror(env);
    return result != 0;
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_nonFullScreenPageMode
  (JNIEnv *env, jobject jobj, jobject opdf, jint i)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_nonFullScreenPageMode(pdf, i);
    checkerror(env);
}
JNIEXPORT jint JNICALL Java_com_coherentpdf_Jcpdf_getNonFullScreenPageMode
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int result = cpdf_getNonFullScreenPageMode(pdf);
    checkerror(env);
    return result;
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_openAtPage
  (JNIEnv *env, jobject jobj, jobject opdf, jboolean fit, jint pagenumber)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_openAtPage(pdf, fit, pagenumber);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XopenAtPageCustom
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_openAtPageCustom(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XsetMetadataFromFile
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_setMetadataFromFile(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_setMetadataFromByteArray
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray data)
{
    int pdf = getPDF(env, jobj, opdf);
    int len;
    void *memory = getData(env, data, &len);
    cpdf_setMetadataFromByteArray(pdf, memory, len);
    free(memory);
    checkerror(env);
}
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_getMetadata
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int len = 0;
    void *data = cpdf_getMetadata(pdf, &len);
    if (checkerror(env)) return NULL;
    return makeBuffer(env, data, len);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_removeMetadata
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_removeMetadata(pdf);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_createMetadata
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_createMetadata(pdf);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XsetMetadataDate
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_setMetadataDate(pdf, str);
    free(str);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XaddPageLabels
  (JNIEnv *env, jobject jobj, jobject opdf, jint style, jbyteArray p, jint offset, jbyteArray r, jboolean progress)
{
    int pdf = getPDF(env, jobj, opdf);
    char *prefix = getString(env, p);
    char *range = getString(env, r);
    cpdf_addPageLabels(pdf, style, prefix, offset, range, progress);
    free(prefix);
    free(range);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_removePageLabels
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_removePageLabels(pdf);
    checkerror(env);
}
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_XgetPageLabelStringForPage
  (JNIEnv *env, jobject jobj, jobject opdf, jint i)
{
    int pdf = getPDF(env, jobj, opdf);
    char *result = cpdf_getPageLabelStringForPage(pdf, i);
    if (checkerror(env)) return NULL;
    return makeString(env, result);
}

/* Returns columns: int[] style, byte[][] prefix, int[] startpage, int[]
 * startvalue. */
JNIEXPORT jobjectArray JNICALL Java_com_coherentpdf_Jcpdf_XgetPageLabels
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int n = 0;
    struct cpdf_pageLabel *labels = cpdf_getPageLabels(pdf, &n);
    if (checkerror(env)) return NULL;
    int *styles = malloc((n + 1) * sizeof(int));
    int *startpages = malloc((n + 1) * sizeof(int));
    int *startvalues = malloc((n + 1) * sizeof(int));
    char **prefixes = malloc((n + 1) * sizeof(char *));
    for (int x = 0; x < n; x++)
    {
        styles[x] = labels[x].style;
        prefixes[x] = labels[x].prefix;
        startpages[x] = labels[x].startpage;
        startvalues[x] = labels[x].startvalue;
    }
    jobjectArray cols = makeColumns(env, 4);
    setColumn(env, cols, 0, makeInts(env, styles, n));
    setColumn(env, cols, 1, makeStrings(env, prefixes, n));
    setColumn(env, cols, 2, makeInts(env, startpages, n));
    setColumn(env, cols, 3, makeInts(env, startvalues, n));
    free(styles);
    free(startpages);
    free(startvalues);
    free(prefixes);
    cpdf_free(labels);
    return cols;
}

JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_compositionJSON
  (JNIEnv *env, jobject jobj, jint filesize, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int len = 0;
    void *data = cpdf_compositionJSON(filesize, pdf, &len);
    if (checkerror(env)) return NULL;
    return makeBuffer(env, data, len);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XsetLanguage
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_setLanguage(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_XgetLanguage
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    char *result = cpdf_getLanguage(pdf);
    if (checkerror(env)) return NULL;
    return makeString(env, result);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_removeAllMetadata
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_removeAllMetadata(pdf);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_addPageLabelsJSON
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray data)
{
    int pdf = getPDF(env, jobj, opdf);
    int len;
    void *memory = getData(env, data, &len);
    cpdf_addPageLabelsJSON(pdf, memory, len);
    free(memory);
    checkerror(env);
}
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_signatureInfoJSON
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int len = 0;
    void *data = cpdf_signatureInfoJSON(pdf, &len);
    if (checkerror(env)) return NULL;
    return makeBuffer(env, data, len);
}

/* CHAPTER 12. File Attachments */

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XattachFile
  (JNIEnv *env, jobject jobj, jbyteArray f, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    char *filename = getString(env, f);
    cpdf_attachFile(filename, pdf);
    free(filename);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XattachFileToPage
  (JNIEnv *env, jobject jobj, jbyteArray f, jobject opdf, jint pagenumber)
{
    int pdf = getPDF(env, jobj, opdf);
    char *filename = getString(env, f);
    cpdf_attachFileToPage(filename, pdf, pagenumber);
    free(filename);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XattachFileFromMemory
  (JNIEnv *env, jobject jobj, jbyteArray data, jbyteArray f, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int len;
    void *memory = getRetainedData(env, data, &len);
    char *filename = getString(env, f);
    cpdf_attachFileFromMemory(memory, len, filename, pdf);
    free(filename);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XattachFileToPageFromMemory
  (JNIEnv *env, jobject jobj, jbyteArray data, jbyteArray f, jobject opdf, jint pagenumber)
{
    int pdf = getPDF(env, jobj, opdf);
    int len;
    void *memory = getRetainedData(env, data, &len);
    char *filename = getString(env, f);
    cpdf_attachFileToPageFromMemory(memory, len, filename, pdf, pagenumber);
    free(filename);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_removeAttachedFiles
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_removeAttachedFiles(pdf);
    checkerror(env);
}

/* Returns columns: byte[][] name, int[] page, byte[][] description, byte[][]
 * relationship, byte[][] data. */
JNIEXPORT jobjectArray JNICALL Java_com_coherentpdf_Jcpdf_XgetAttachments
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int n = 0;
    struct cpdf_attachment *atts = cpdf_getAttachments(pdf, &n);
    if (checkerror(env)) return NULL;
    int *pages = malloc((n + 1) * sizeof(int));
    char **names = malloc((n + 1) * sizeof(char *));
    char **descriptions = malloc((n + 1) * sizeof(char *));
    char **relationships = malloc((n + 1) * sizeof(char *));
    jclass bytes = (*env)->FindClass(env, "[B");
    jobjectArray datas = (*env)->NewObjectArray(env, n, bytes, NULL);
    for (int x = 0; x < n; x++)
    {
        names[x] = atts[x].name;
        pages[x] = atts[x].page;
        descriptions[x] = atts[x].description;
        relationships[x] = atts[x].relationship;
        int len = atts[x].data == NULL ? 0 : atts[x].length;
        jbyteArray d = (*env)->NewByteArray(env, len);
        if (len > 0) (*env)->SetByteArrayRegion(env, d, 0, len, (const jbyte *) atts[x].data);
        (*env)->SetObjectArrayElement(env, datas, x, d);
        (*env)->DeleteLocalRef(env, d);
    }
    jobjectArray cols = makeColumns(env, 5);
    setColumn(env, cols, 0, makeStrings(env, names, n));
    setColumn(env, cols, 1, makeInts(env, pages, n));
    setColumn(env, cols, 2, makeStrings(env, descriptions, n));
    setColumn(env, cols, 3, makeStrings(env, relationships, n));
    setColumn(env, cols, 4, datas);
    free(pages);
    free(names);
    free(descriptions);
    free(relationships);
    cpdf_free(atts);
    return cols;
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XattachFileExtended
  (JNIEnv *env, jobject jobj, jbyteArray f, jobject opdf, jint pagenumber, jbyteArray r, jbyteArray d)
{
    int pdf = getPDF(env, jobj, opdf);
    char *filename = getString(env, f);
    char *relationship = getString(env, r);
    char *description = getString(env, d);
    cpdf_attachFileExtended(filename, pdf, pagenumber, relationship, description);
    free(filename);
    free(relationship);
    free(description);
    checkerror(env);
}

JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_attachmentsJSON
  (JNIEnv *env, jobject jobj, jobject opdf, jboolean b)
{
    int pdf = getPDF(env, jobj, opdf);
    int len = 0;
    void *data = cpdf_attachmentsJSON(pdf, b, &len);
    if (checkerror(env)) return NULL;
    return makeBuffer(env, data, len);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_addAttachmentsJSON
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray data)
{
    int pdf = getPDF(env, jobj, opdf);
    int len;
    void *memory = getData(env, data, &len);
    cpdf_addAttachmentsJSON(pdf, memory, len);
    free(memory);
    checkerror(env);
}

/* CHAPTER 13. Images */

/* Returns columns: int[] objnum, byte[][] pages, byte[][] name, int[] width,
 * int[] height, int[] size, int[] bpc, byte[][] colspace, byte[][] filter. */
JNIEXPORT jobjectArray JNICALL Java_com_coherentpdf_Jcpdf_XgetImages
  (JNIEnv *env, jobject jobj, jobject opdf, jboolean inl)
{
    int pdf = getPDF(env, jobj, opdf);
    int n = 0;
    struct cpdf_image *imgs = cpdf_getImages(pdf, inl, &n);
    if (checkerror(env)) return NULL;
    int *objnums = malloc((n + 1) * sizeof(int));
    int *widths = malloc((n + 1) * sizeof(int));
    int *heights = malloc((n + 1) * sizeof(int));
    int *sizes = malloc((n + 1) * sizeof(int));
    int *bpcs = malloc((n + 1) * sizeof(int));
    char **pages = malloc((n + 1) * sizeof(char *));
    char **names = malloc((n + 1) * sizeof(char *));
    char **colspaces = malloc((n + 1) * sizeof(char *));
    char **filters = malloc((n + 1) * sizeof(char *));
    for (int x = 0; x < n; x++)
    {
        objnums[x] = imgs[x].objnum;
        pages[x] = imgs[x].pages;
        names[x] = imgs[x].name;
        widths[x] = imgs[x].width;
        heights[x] = imgs[x].height;
        sizes[x] = imgs[x].size;
        bpcs[x] = imgs[x].bpc;
        colspaces[x] = imgs[x].colspace;
        filters[x] = imgs[x].filter;
    }
    jobjectArray cols = makeColumns(env, 9);
    setColumn(env, cols, 0, makeInts(env, objnums, n));
    setColumn(env, cols, 1, makeStrings(env, pages, n));
    setColumn(env, cols, 2, makeStrings(env, names, n));
    setColumn(env, cols, 3, makeInts(env, widths, n));
    setColumn(env, cols, 4, makeInts(env, heights, n));
    setColumn(env, cols, 5, makeInts(env, sizes, n));
    setColumn(env, cols, 6, makeInts(env, bpcs, n));
    setColumn(env, cols, 7, makeStrings(env, colspaces, n));
    setColumn(env, cols, 8, makeStrings(env, filters, n));
    free(objnums);
    free(widths);
    free(heights);
    free(sizes);
    free(bpcs);
    free(pages);
    free(names);
    free(colspaces);
    free(filters);
    cpdf_free(imgs);
    return cols;
}

/* Returns columns: int[] page, byte[][] name, int[] xpixels, int[] ypixels,
 * double[] xres, double[] yres, int[] objnum. */
JNIEXPORT jobjectArray JNICALL Java_com_coherentpdf_Jcpdf_XgetImageResolution
  (JNIEnv *env, jobject jobj, jobject opdf, jdouble res, jboolean inl)
{
    int pdf = getPDF(env, jobj, opdf);
    int n = 0;
    struct cpdf_imageResolution *rs = cpdf_getImageResolution(pdf, res, inl, &n);
    if (checkerror(env)) return NULL;
    int *pages = malloc((n + 1) * sizeof(int));
    int *xpixels = malloc((n + 1) * sizeof(int));
    int *ypixels = malloc((n + 1) * sizeof(int));
    int *objnums = malloc((n + 1) * sizeof(int));
    double *xres = malloc((n + 1) * sizeof(double));
    double *yres = malloc((n + 1) * sizeof(double));
    char **names = malloc((n + 1) * sizeof(char *));
    for (int x = 0; x < n; x++)
    {
        pages[x] = rs[x].page;
        names[x] = rs[x].name;
        xpixels[x] = rs[x].xpixels;
        ypixels[x] = rs[x].ypixels;
        xres[x] = rs[x].xres;
        yres[x] = rs[x].yres;
        objnums[x] = rs[x].objnum;
    }
    jobjectArray cols = makeColumns(env, 7);
    setColumn(env, cols, 0, makeInts(env, pages, n));
    setColumn(env, cols, 1, makeStrings(env, names, n));
    setColumn(env, cols, 2, makeInts(env, xpixels, n));
    setColumn(env, cols, 3, makeInts(env, ypixels, n));
    setColumn(env, cols, 4, makeDoubles(env, xres, n));
    setColumn(env, cols, 5, makeDoubles(env, yres, n));
    setColumn(env, cols, 6, makeInts(env, objnums, n));
    free(pages);
    free(xpixels);
    free(ypixels);
    free(objnums);
    free(xres);
    free(yres);
    free(names);
    cpdf_free(rs);
    return cols;
}

JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_imageResolutionJSON
  (JNIEnv *env, jobject jobj, jobject opdf, jdouble res, jboolean inl)
{
    int pdf = getPDF(env, jobj, opdf);
    int len = 0;
    void *data = cpdf_imageResolutionJSON(pdf, &len, res, inl);
    if (checkerror(env)) return NULL;
    return makeBuffer(env, data, len);
}

JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_imagesJSON
  (JNIEnv *env, jobject jobj, jobject opdf, jboolean b)
{
    int pdf = getPDF(env, jobj, opdf);
    int len = 0;
    void *data = cpdf_imagesJSON(pdf, b, &len);
    if (checkerror(env)) return NULL;
    return makeBuffer(env, data, len);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XextractImages
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray r, jbyteArray s, jboolean merge_masks, jboolean inl)
{
    int pdf = getPDF(env, jobj, opdf);
    char *range = getString(env, r);
    char *spec = getString(env, s);
    cpdf_extractImages(pdf, range, spec, merge_masks, inl);
    free(range);
    free(spec);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XextractSingleImage
  (JNIEnv *env, jobject jobj, jobject opdf, jint objnum, jbyteArray f, jboolean merge_masks)
{
    int pdf = getPDF(env, jobj, opdf);
    char *filename = getString(env, f);
    cpdf_extractSingleImage(pdf, objnum, filename, merge_masks);
    free(filename);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XprocessImages
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray r, jdouble jpeg_quality, jdouble jpeg_quality_lossless, jdouble jpeg2000_quality_lossless, jbyteArray m, jdouble dpi_threshold, jdouble resample_factor, jdouble jpeg_to_jpeg_scale, jdouble jpeg_to_jpeg_dpi, jboolean force)
{
    int pdf = getPDF(env, jobj, opdf);
    char *range = getString(env, r);
    char *method = getString(env, m);
    cpdf_processImages(pdf, range, jpeg_quality, jpeg_quality_lossless, jpeg2000_quality_lossless, method, dpi_threshold, resample_factor, jpeg_to_jpeg_scale, jpeg_to_jpeg_dpi, force);
    free(range);
    free(method);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_Xrasterize
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jbyteArray s2, jdouble d)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    char *str2 = getString(env, s2);
    cpdf_rasterize(pdf, str, str2, d);
    free(str);
    free(str2);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XoutputImages
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray r, jbyteArray s, jbyteArray d, jdouble res)
{
    int pdf = getPDF(env, jobj, opdf);
    char *range = getString(env, r);
    char *spec = getString(env, s);
    char *device = getString(env, d);
    cpdf_outputImages(pdf, range, spec, device, res);
    free(range);
    free(spec);
    free(device);
    checkerror(env);
}

/* CHAPTER 14. Fonts */

/* Returns columns: int[] page, byte[][] name, byte[][] type, byte[][]
 * encoding. */
JNIEXPORT jobjectArray JNICALL Java_com_coherentpdf_Jcpdf_XgetFonts
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int n = 0;
    struct cpdf_font *fonts = cpdf_getFonts(pdf, &n);
    if (checkerror(env)) return NULL;
    int *pages = malloc((n + 1) * sizeof(int));
    char **names = malloc((n + 1) * sizeof(char *));
    char **types = malloc((n + 1) * sizeof(char *));
    char **encodings = malloc((n + 1) * sizeof(char *));
    for (int x = 0; x < n; x++)
    {
        pages[x] = fonts[x].page;
        names[x] = fonts[x].name;
        types[x] = fonts[x].type;
        encodings[x] = fonts[x].encoding;
    }
    jobjectArray cols = makeColumns(env, 4);
    setColumn(env, cols, 0, makeInts(env, pages, n));
    setColumn(env, cols, 1, makeStrings(env, names, n));
    setColumn(env, cols, 2, makeStrings(env, types, n));
    setColumn(env, cols, 3, makeStrings(env, encodings, n));
    free(pages);
    free(names);
    free(types);
    free(encodings);
    cpdf_free(fonts);
    return cols;
}

JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_fontsJSON
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int len = 0;
    void *data = cpdf_fontsJSON(pdf, &len);
    if (checkerror(env)) return NULL;
    return makeBuffer(env, data, len);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_removeFonts
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_removeFonts(pdf);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XcopyFont
  (JNIEnv *env, jobject jobj, jobject ofrom, jobject oto, jbyteArray r, jint pagenumber, jbyteArray f)
{
    int from = getPDF(env, jobj, ofrom);
    int to = getPDF(env, jobj, oto);
    char *range = getString(env, r);
    char *fontname = getString(env, f);
    cpdf_copyFont(from, to, range, pagenumber, fontname);
    free(range);
    free(fontname);
    checkerror(env);
}

/* Returns columns: int[] page, byte[][] name, byte[][] type, byte[][]
 * basefont, byte[][] encoding. */
JNIEXPORT jobjectArray JNICALL Java_com_coherentpdf_Jcpdf_XgetMissingFonts
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray r)
{
    int pdf = getPDF(env, jobj, opdf);
    char *range = getString(env, r);
    int n = 0;
    struct cpdf_missingFont *fonts = cpdf_getMissingFonts(pdf, range, &n);
    free(range);
    if (checkerror(env)) return NULL;
    int *pages = malloc((n + 1) * sizeof(int));
    char **names = malloc((n + 1) * sizeof(char *));
    char **types = malloc((n + 1) * sizeof(char *));
    char **basefonts = malloc((n + 1) * sizeof(char *));
    char **encodings = malloc((n + 1) * sizeof(char *));
    for (int x = 0; x < n; x++)
    {
        pages[x] = fonts[x].page;
        names[x] = fonts[x].name;
        types[x] = fonts[x].type;
        basefonts[x] = fonts[x].basefont;
        encodings[x] = fonts[x].encoding;
    }
    jobjectArray cols = makeColumns(env, 5);
    setColumn(env, cols, 0, makeInts(env, pages, n));
    setColumn(env, cols, 1, makeStrings(env, names, n));
    setColumn(env, cols, 2, makeStrings(env, types, n));
    setColumn(env, cols, 3, makeStrings(env, basefonts, n));
    setColumn(env, cols, 4, makeStrings(env, encodings, n));
    free(pages);
    free(names);
    free(types);
    free(basefonts);
    free(encodings);
    cpdf_free(fonts);
    return cols;
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XembedMissingFonts
  (JNIEnv *env, jobject jobj, jbyteArray s, jbyteArray s2)
{
    char *str = getString(env, s);
    char *str2 = getString(env, s2);
    cpdf_embedMissingFonts(str, str2);
    free(str);
    free(str2);
    checkerror(env);
}

JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_XextractFontFile
  (JNIEnv *env, jobject jobj, jobject opdf, jint pagenumber, jbyteArray f)
{
    int pdf = getPDF(env, jobj, opdf);
    char *fontname = getString(env, f);
    int len = 0;
    void *data = cpdf_extractFontFile(pdf, pagenumber, fontname, &len);
    free(fontname);
    if (checkerror(env)) return NULL;
    return makeBuffer(env, data, len);
}

/* Returns columns: int[] code, byte[][] unicode, byte[][] utf8, byte[][]
 * unicodename, byte[][] glyphname. */
JNIEXPORT jobjectArray JNICALL Java_com_coherentpdf_Jcpdf_XgetFontTable
  (JNIEnv *env, jobject jobj, jobject opdf, jint pagenumber, jbyteArray f)
{
    int pdf = getPDF(env, jobj, opdf);
    char *fontname = getString(env, f);
    int n = 0;
    struct cpdf_fontTableEntry *table = cpdf_getFontTable(pdf, pagenumber, fontname, &n);
    free(fontname);
    if (checkerror(env)) return NULL;
    int *codes = malloc((n + 1) * sizeof(int));
    char **unicodes = malloc((n + 1) * sizeof(char *));
    char **utf8s = malloc((n + 1) * sizeof(char *));
    char **unicodenames = malloc((n + 1) * sizeof(char *));
    char **glyphnames = malloc((n + 1) * sizeof(char *));
    for (int x = 0; x < n; x++)
    {
        codes[x] = table[x].code;
        unicodes[x] = table[x].unicode;
        utf8s[x] = table[x].utf8;
        unicodenames[x] = table[x].unicodename;
        glyphnames[x] = table[x].glyphname;
    }
    jobjectArray cols = makeColumns(env, 5);
    setColumn(env, cols, 0, makeInts(env, codes, n));
    setColumn(env, cols, 1, makeStrings(env, unicodes, n));
    setColumn(env, cols, 2, makeStrings(env, utf8s, n));
    setColumn(env, cols, 3, makeStrings(env, unicodenames, n));
    setColumn(env, cols, 4, makeStrings(env, glyphnames, n));
    free(codes);
    free(unicodes);
    free(utf8s);
    free(unicodenames);
    free(glyphnames);
    cpdf_free(table);
    return cols;
}

/* CHAPTER 15. PDF and JSON */

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_JSONUTF8
  (JNIEnv *env, jobject jobj, jboolean b)
{
    cpdf_JSONUTF8(b);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XoutputJSON
  (JNIEnv *env, jobject jobj, jbyteArray f, jboolean parse_content, jboolean no_stream_data, jboolean decompress_streams, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    char *filename = getString(env, f);
    cpdf_outputJSON(filename, parse_content, no_stream_data, decompress_streams, pdf);
    free(filename);
    checkerror(env);
}

JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_outputJSONMemory
  (JNIEnv *env, jobject jobj, jobject opdf, jboolean parse_content, jboolean no_stream_data, jboolean decompress_streams)
{
    int pdf = getPDF(env, jobj, opdf);
    int len = 0;
    void *data = cpdf_outputJSONMemory(pdf, parse_content, no_stream_data, decompress_streams, &len);
    if (checkerror(env)) return NULL;
    return makeBuffer(env, data, len);
}

JNIEXPORT jobject JNICALL Java_com_coherentpdf_Jcpdf_XfromJSON
  (JNIEnv *env, jobject jobj, jbyteArray s)
{
    char *str = getString(env, s);
    int result = cpdf_fromJSON(str);
    free(str);
    if (checkerror(env)) return NULL;
    return makePDF(env, jobj, result);
}
JNIEXPORT jobject JNICALL Java_com_coherentpdf_Jcpdf_fromJSONMemory
  (JNIEnv *env, jobject jobj, jbyteArray data)
{
    int len;
    void *memory = getData(env, data, &len);
    int result = cpdf_fromJSONMemory(memory, len);
    free(memory);
    if (checkerror(env)) return NULL;
    return makePDF(env, jobj, result);
}
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_XpageContentJSON
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    int len = 0;
    void *data = cpdf_pageContentJSON(pdf, str, &len);
    free(str);
    if (checkerror(env)) return NULL;
    return makeBuffer(env, data, len);
}

/* CHAPTER 16. Optional Content Groups */

JNIEXPORT jobjectArray JNICALL Java_com_coherentpdf_Jcpdf_XgetOCGList
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int n = 0;
    char **strs = cpdf_getOCGList(pdf, &n);
    if (checkerror(env)) return NULL;
    jobjectArray result = makeStrings(env, strs, n);
    cpdf_free(strs);
    return result;
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XOCGRename
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jbyteArray s2)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    char *str2 = getString(env, s2);
    cpdf_OCGRename(pdf, str, str2);
    free(str);
    free(str2);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_OCGOrderAll
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_OCGOrderAll(pdf);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_OCGRemove
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_OCGRemove(pdf);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XOCGReplace
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_OCGReplace(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_OCGCoalesce
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_OCGCoalesce(pdf);
    checkerror(env);
}

/* CHAPTER 17. Creating New PDFs */

JNIEXPORT jobject JNICALL Java_com_coherentpdf_Jcpdf_blankDocument
  (JNIEnv *env, jobject jobj, jdouble w, jdouble h, jint pages)
{
    int result = cpdf_blankDocument(w, h, pages);
    if (checkerror(env)) return NULL;
    return makePDF(env, jobj, result);
}

JNIEXPORT jobject JNICALL Java_com_coherentpdf_Jcpdf_blankDocumentPaper
  (JNIEnv *env, jobject jobj, jint a, jint b)
{
    int result = cpdf_blankDocumentPaper(a, b);
    if (checkerror(env)) return NULL;
    return makePDF(env, jobj, result);
}

JNIEXPORT jobject JNICALL Java_com_coherentpdf_Jcpdf_XtextToPDF
  (JNIEnv *env, jobject jobj, jdouble w, jdouble h, jbyteArray f, jdouble fontsize, jdouble r, jdouble g, jdouble b, jdouble margin, jbyteArray fn)
{
    char *font = getString(env, f);
    char *filename = getString(env, fn);
    int result = cpdf_textToPDF(w, h, font, fontsize, r, g, b, margin, filename);
    free(font);
    free(filename);
    if (checkerror(env)) return NULL;
    return makePDF(env, jobj, result);
}

JNIEXPORT jobject JNICALL Java_com_coherentpdf_Jcpdf_XtextToPDFMemory
  (JNIEnv *env, jobject jobj, jdouble w, jdouble h, jbyteArray f, jdouble fontsize, jdouble r, jdouble g, jdouble b, jdouble margin, jbyteArray data)
{
    char *font = getString(env, f);
    int len;
    void *memory = getData(env, data, &len);
    int result = cpdf_textToPDFMemory(w, h, font, fontsize, r, g, b, margin, memory, len);
    free(font);
    free(memory);
    if (checkerror(env)) return NULL;
    return makePDF(env, jobj, result);
}

JNIEXPORT jobject JNICALL Java_com_coherentpdf_Jcpdf_XtextToPDFPaper
  (JNIEnv *env, jobject jobj, jint papersize, jbyteArray f, jdouble fontsize, jdouble r, jdouble g, jdouble b, jdouble margin, jbyteArray fn)
{
    char *font = getString(env, f);
    char *filename = getString(env, fn);
    int result = cpdf_textToPDFPaper(papersize, font, fontsize, r, g, b, margin, filename);
    free(font);
    free(filename);
    if (checkerror(env)) return NULL;
    return makePDF(env, jobj, result);
}

JNIEXPORT jobject JNICALL Java_com_coherentpdf_Jcpdf_XtextToPDFPaperMemory
  (JNIEnv *env, jobject jobj, jint papersize, jbyteArray f, jdouble fontsize, jdouble r, jdouble g, jdouble b, jdouble margin, jbyteArray data)
{
    char *font = getString(env, f);
    int len;
    void *memory = getData(env, data, &len);
    int result = cpdf_textToPDFPaperMemory(papersize, font, fontsize, r, g, b, margin, memory, len);
    free(font);
    free(memory);
    if (checkerror(env)) return NULL;
    return makePDF(env, jobj, result);
}

JNIEXPORT jobject JNICALL Java_com_coherentpdf_Jcpdf_XfromPNG
  (JNIEnv *env, jobject jobj, jbyteArray s)
{
    char *str = getString(env, s);
    int result = cpdf_fromPNG(str);
    free(str);
    if (checkerror(env)) return NULL;
    return makePDF(env, jobj, result);
}
JNIEXPORT jobject JNICALL Java_com_coherentpdf_Jcpdf_fromPNGMemory
  (JNIEnv *env, jobject jobj, jbyteArray data)
{
    int len;
    void *memory = getData(env, data, &len);
    int result = cpdf_fromPNGMemory(memory, len);
    free(memory);
    if (checkerror(env)) return NULL;
    return makePDF(env, jobj, result);
}
JNIEXPORT jobject JNICALL Java_com_coherentpdf_Jcpdf_XfromJPEG
  (JNIEnv *env, jobject jobj, jbyteArray s)
{
    char *str = getString(env, s);
    int result = cpdf_fromJPEG(str);
    free(str);
    if (checkerror(env)) return NULL;
    return makePDF(env, jobj, result);
}
JNIEXPORT jobject JNICALL Java_com_coherentpdf_Jcpdf_fromJPEGMemory
  (JNIEnv *env, jobject jobj, jbyteArray data)
{
    int len;
    void *memory = getData(env, data, &len);
    int result = cpdf_fromJPEGMemory(memory, len);
    free(memory);
    if (checkerror(env)) return NULL;
    return makePDF(env, jobj, result);
}

JNIEXPORT jobject JNICALL Java_com_coherentpdf_Jcpdf_XblankDocumentPDFUA
  (JNIEnv *env, jobject jobj, jint subformat, jbyteArray t, jint papersize, jint pages)
{
    char *title = getString(env, t);
    int result = cpdf_blankDocumentPDFUA(subformat, title, papersize, pages);
    free(title);
    if (checkerror(env)) return NULL;
    return makePDF(env, jobj, result);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_Xportfolio
  (JNIEnv *env, jobject jobj, jobject opdf, jobjectArray f, jobjectArray r, jobjectArray d)
{
    int pdf = getPDF(env, jobj, opdf);
    int n, nr, nd;
    char **filenames = getStrings(env, f, &n);
    char **relationships = getStrings(env, r, &nr);
    char **descriptions = getStrings(env, d, &nd);
    if (nr != n || nd != n)
    {
        freeStrings(filenames, n);
        freeStrings(relationships, nr);
        freeStrings(descriptions, nd);
        jclass cls = (*env)->FindClass(env, "com/coherentpdf/Jcpdf$CpdfError");
        if (cls != NULL) (*env)->ThrowNew(env, cls, "portfolio: arrays must be of equal length");
        return;
    }
    cpdf_portfolio(pdf, (const char **) filenames, (const char **) relationships, (const char **) descriptions, n);
    freeStrings(filenames, n);
    freeStrings(relationships, nr);
    freeStrings(descriptions, nd);
    checkerror(env);
}

/* CHAPTER 18. Drawing on PDFs */

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawBegin
  (JNIEnv *env, jobject jobj)
{
    cpdf_drawBegin();
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XdrawEnd
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_drawEnd(pdf, str);
    free(str);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XdrawEndExtended
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray r, jboolean underneath, jint bates, jbyteArray f)
{
    int pdf = getPDF(env, jobj, opdf);
    char *range = getString(env, r);
    char *filename = getString(env, f);
    cpdf_drawEndExtended(pdf, range, underneath, bates, filename);
    free(range);
    free(filename);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawRect
  (JNIEnv *env, jobject jobj, jdouble a, jdouble b, jdouble c, jdouble d)
{
    cpdf_drawRect(a, b, c, d);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawTo
  (JNIEnv *env, jobject jobj, jdouble a, jdouble b)
{
    cpdf_drawTo(a, b);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawLine
  (JNIEnv *env, jobject jobj, jdouble a, jdouble b)
{
    cpdf_drawLine(a, b);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawBez
  (JNIEnv *env, jobject jobj, jdouble a, jdouble b, jdouble c, jdouble d, jdouble e, jdouble f)
{
    cpdf_drawBez(a, b, c, d, e, f);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawBez23
  (JNIEnv *env, jobject jobj, jdouble a, jdouble b, jdouble c, jdouble d)
{
    cpdf_drawBez23(a, b, c, d);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawBez13
  (JNIEnv *env, jobject jobj, jdouble a, jdouble b, jdouble c, jdouble d)
{
    cpdf_drawBez13(a, b, c, d);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawCircle
  (JNIEnv *env, jobject jobj, jdouble a, jdouble b, jdouble c)
{
    cpdf_drawCircle(a, b, c);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawStroke
  (JNIEnv *env, jobject jobj)
{
    cpdf_drawStroke();
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawFill
  (JNIEnv *env, jobject jobj)
{
    cpdf_drawFill();
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawFillEo
  (JNIEnv *env, jobject jobj)
{
    cpdf_drawFillEo();
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawStrokeFill
  (JNIEnv *env, jobject jobj)
{
    cpdf_drawStrokeFill();
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawStrokeFillEo
  (JNIEnv *env, jobject jobj)
{
    cpdf_drawStrokeFillEo();
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawClose
  (JNIEnv *env, jobject jobj)
{
    cpdf_drawClose();
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawClip
  (JNIEnv *env, jobject jobj)
{
    cpdf_drawClip();
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawClipEo
  (JNIEnv *env, jobject jobj)
{
    cpdf_drawClipEo();
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawStrokeColGrey
  (JNIEnv *env, jobject jobj, jdouble a)
{
    cpdf_drawStrokeColGrey(a);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawStrokeColRGB
  (JNIEnv *env, jobject jobj, jdouble a, jdouble b, jdouble c)
{
    cpdf_drawStrokeColRGB(a, b, c);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawStrokeColCYMK
  (JNIEnv *env, jobject jobj, jdouble a, jdouble b, jdouble c, jdouble d)
{
    cpdf_drawStrokeColCYMK(a, b, c, d);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawFillColGrey
  (JNIEnv *env, jobject jobj, jdouble a)
{
    cpdf_drawFillColGrey(a);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawFillColRGB
  (JNIEnv *env, jobject jobj, jdouble a, jdouble b, jdouble c)
{
    cpdf_drawFillColRGB(a, b, c);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawFillColCYMK
  (JNIEnv *env, jobject jobj, jdouble a, jdouble b, jdouble c, jdouble d)
{
    cpdf_drawFillColCYMK(a, b, c, d);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawThick
  (JNIEnv *env, jobject jobj, jdouble a)
{
    cpdf_drawThick(a);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawCap
  (JNIEnv *env, jobject jobj, jint i)
{
    cpdf_drawCap(i);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawJoin
  (JNIEnv *env, jobject jobj, jint i)
{
    cpdf_drawJoin(i);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawMiter
  (JNIEnv *env, jobject jobj, jdouble a)
{
    cpdf_drawMiter(a);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XdrawDash
  (JNIEnv *env, jobject jobj, jbyteArray s)
{
    char *str = getString(env, s);
    cpdf_drawDash(str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawPush
  (JNIEnv *env, jobject jobj)
{
    cpdf_drawPush();
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawPop
  (JNIEnv *env, jobject jobj)
{
    cpdf_drawPop();
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawMatrix
  (JNIEnv *env, jobject jobj, jdouble a, jdouble b, jdouble c, jdouble d, jdouble e, jdouble f)
{
    cpdf_drawMatrix(a, b, c, d, e, f);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawMTrans
  (JNIEnv *env, jobject jobj, jdouble a, jdouble b)
{
    cpdf_drawMTrans(a, b);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawMRot
  (JNIEnv *env, jobject jobj, jdouble a, jdouble b, jdouble c)
{
    cpdf_drawMRot(a, b, c);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawMScale
  (JNIEnv *env, jobject jobj, jdouble a, jdouble b, jdouble c, jdouble d)
{
    cpdf_drawMScale(a, b, c, d);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawMShearX
  (JNIEnv *env, jobject jobj, jdouble a, jdouble b, jdouble c)
{
    cpdf_drawMShearX(a, b, c);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawMShearY
  (JNIEnv *env, jobject jobj, jdouble a, jdouble b, jdouble c)
{
    cpdf_drawMShearY(a, b, c);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawXObjBBox
  (JNIEnv *env, jobject jobj, jdouble a, jdouble b, jdouble c, jdouble d)
{
    cpdf_drawXObjBBox(a, b, c, d);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XdrawXObj
  (JNIEnv *env, jobject jobj, jbyteArray s)
{
    char *str = getString(env, s);
    cpdf_drawXObj(str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawEndXObj
  (JNIEnv *env, jobject jobj)
{
    cpdf_drawEndXObj();
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XdrawUse
  (JNIEnv *env, jobject jobj, jbyteArray s)
{
    char *str = getString(env, s);
    cpdf_drawUse(str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XdrawJPEG
  (JNIEnv *env, jobject jobj, jbyteArray s, jbyteArray s2)
{
    char *str = getString(env, s);
    char *str2 = getString(env, s2);
    cpdf_drawJPEG(str, str2);
    free(str);
    free(str2);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XdrawJPEGMemory
  (JNIEnv *env, jobject jobj, jbyteArray s, jbyteArray data)
{
    char *str = getString(env, s);
    int len;
    void *memory = getRetainedData(env, data, &len);
    cpdf_drawJPEGMemory(str, memory, len);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XdrawPNG
  (JNIEnv *env, jobject jobj, jbyteArray s, jbyteArray s2)
{
    char *str = getString(env, s);
    char *str2 = getString(env, s2);
    cpdf_drawPNG(str, str2);
    free(str);
    free(str2);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XdrawPNGMemory
  (JNIEnv *env, jobject jobj, jbyteArray s, jbyteArray data)
{
    char *str = getString(env, s);
    int len;
    void *memory = getRetainedData(env, data, &len);
    cpdf_drawPNGMemory(str, memory, len);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XdrawImage
  (JNIEnv *env, jobject jobj, jbyteArray s)
{
    char *str = getString(env, s);
    cpdf_drawImage(str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawFillOpacity
  (JNIEnv *env, jobject jobj, jdouble a)
{
    cpdf_drawFillOpacity(a);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawStrokeOpacity
  (JNIEnv *env, jobject jobj, jdouble a)
{
    cpdf_drawStrokeOpacity(a);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawBT
  (JNIEnv *env, jobject jobj)
{
    cpdf_drawBT();
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawET
  (JNIEnv *env, jobject jobj)
{
    cpdf_drawET();
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XdrawFont
  (JNIEnv *env, jobject jobj, jbyteArray s)
{
    char *str = getString(env, s);
    cpdf_drawFont(str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawFontSize
  (JNIEnv *env, jobject jobj, jdouble a)
{
    cpdf_drawFontSize(a);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XdrawText
  (JNIEnv *env, jobject jobj, jbyteArray s)
{
    char *str = getString(env, s);
    cpdf_drawText(str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XdrawSText
  (JNIEnv *env, jobject jobj, jbyteArray s)
{
    char *str = getString(env, s);
    cpdf_drawSText(str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawLeading
  (JNIEnv *env, jobject jobj, jdouble a)
{
    cpdf_drawLeading(a);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawCharSpace
  (JNIEnv *env, jobject jobj, jdouble a)
{
    cpdf_drawCharSpace(a);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawWordSpace
  (JNIEnv *env, jobject jobj, jdouble a)
{
    cpdf_drawWordSpace(a);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawTextScale
  (JNIEnv *env, jobject jobj, jdouble a)
{
    cpdf_drawTextScale(a);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawRenderMode
  (JNIEnv *env, jobject jobj, jint i)
{
    cpdf_drawRenderMode(i);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawRise
  (JNIEnv *env, jobject jobj, jdouble a)
{
    cpdf_drawRise(a);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawNL
  (JNIEnv *env, jobject jobj)
{
    cpdf_drawNL();
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_drawNewPage
  (JNIEnv *env, jobject jobj)
{
    cpdf_drawNewPage();
    checkerror(env);
}

/* CHAPTER 19. Miscellaneous */

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_Xdraft
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jboolean b)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_draft(pdf, str, b);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XremoveAllText
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_removeAllText(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XblackText
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_blackText(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XblackLines
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_blackLines(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XblackFills
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_blackFills(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XrevealText
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_revealText(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT jobjectArray JNICALL Java_com_coherentpdf_Jcpdf_XgetSpotColours
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int n = 0;
    char **strs = cpdf_getSpotColours(pdf, &n);
    if (checkerror(env)) return NULL;
    jobjectArray result = makeStrings(env, strs, n);
    cpdf_free(strs);
    return result;
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XthinLines
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jdouble d)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_thinLines(pdf, str, d);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_copyId
  (JNIEnv *env, jobject jobj, jobject opdf, jobject opdf2)
{
    int pdf = getPDF(env, jobj, opdf);
    int pdf2 = getPDF(env, jobj, opdf2);
    cpdf_copyId(pdf, pdf2);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_removeId
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_removeId(pdf);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_setVersion
  (JNIEnv *env, jobject jobj, jobject opdf, jint i)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_setVersion(pdf, i);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_setFullVersion
  (JNIEnv *env, jobject jobj, jobject opdf, jint i, jint j)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_setFullVersion(pdf, i, j);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XremoveDictEntry
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_removeDictEntry(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XremoveDictEntrySearch
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jbyteArray s2)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    char *str2 = getString(env, s2);
    cpdf_removeDictEntrySearch(pdf, str, str2);
    free(str);
    free(str2);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XreplaceDictEntry
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jbyteArray s2)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    char *str2 = getString(env, s2);
    cpdf_replaceDictEntry(pdf, str, str2);
    free(str);
    free(str2);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XreplaceDictEntrySearch
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jbyteArray s2, jbyteArray s3)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    char *str2 = getString(env, s2);
    char *str3 = getString(env, s3);
    cpdf_replaceDictEntrySearch(pdf, str, str2, str3);
    free(str);
    free(str2);
    free(str3);
    checkerror(env);
}
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_XgetDictEntries
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    int len = 0;
    void *data = cpdf_getDictEntries(pdf, str, &len);
    free(str);
    if (checkerror(env)) return NULL;
    return makeBuffer(env, data, len);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XremoveClipping
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_removeClipping(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_removeJavaScript
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_removeJavaScript(pdf);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_removeArticleThreads
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_removeArticleThreads(pdf);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_removePagePiece
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_removePagePiece(pdf);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_removeSearchIndex
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_removeSearchIndex(pdf);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_removeOutputIntents
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_removeOutputIntents(pdf);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_removeWebCapture
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_removeWebCapture(pdf);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_removeProcsets
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_removeProcsets(pdf);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_removeAcroForm
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_removeAcroForm(pdf);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_removeThumbnails
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_removeThumbnails(pdf);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_removePageComments
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_removePageComments(pdf);
    checkerror(env);
}
JNIEXPORT jboolean JNICALL Java_com_coherentpdf_Jcpdf_containsJavaScript
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int result = cpdf_containsJavaScript(pdf);
    checkerror(env);
    return result != 0;
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_sanitize
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_sanitize(pdf);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XremoveMarkedContent
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_removeMarkedContent(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_XgetObjJSON
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    int len = 0;
    void *data = cpdf_getObjJSON(pdf, str, &len);
    free(str);
    if (checkerror(env)) return NULL;
    return makeBuffer(env, data, len);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XreplaceObj
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jbyteArray s2)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    char *str2 = getString(env, s2);
    cpdf_replaceObj(pdf, str, str2);
    free(str);
    free(str2);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XremoveObj
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_removeObj(pdf, str);
    free(str);
    checkerror(env);
}

JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_XextractStream
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jboolean decompress)
{
    int pdf = getPDF(env, jobj, opdf);
    char *objspec = getString(env, s);
    int len = 0;
    void *data = cpdf_extractStream(pdf, objspec, decompress, &len);
    free(objspec);
    if (checkerror(env)) return NULL;
    return makeBuffer(env, data, len);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XreplaceStream
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jbyteArray s2)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    char *str2 = getString(env, s2);
    cpdf_replaceStream(pdf, str, str2);
    free(str);
    free(str2);
    checkerror(env);
}

/* CHAPTER 20. Accessibility (PDF/UA) */

JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_XverifyJSON
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    int len = 0;
    void *data = cpdf_verifyJSON(pdf, str, &len);
    free(str);
    if (checkerror(env)) return NULL;
    return makeBuffer(env, data, len);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_markAs
  (JNIEnv *env, jobject jobj, jobject opdf, jint i)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_markAs(pdf, i);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_removeMark
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_removeMark(pdf);
    checkerror(env);
}
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_extractStructTree
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int len = 0;
    void *data = cpdf_extractStructTree(pdf, &len);
    if (checkerror(env)) return NULL;
    return makeBuffer(env, data, len);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_replaceStructTree
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray data)
{
    int pdf = getPDF(env, jobj, opdf);
    int len;
    void *memory = getData(env, data, &len);
    cpdf_replaceStructTree(pdf, memory, len);
    free(memory);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_removeStructTree
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_removeStructTree(pdf);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_markAsArtifact
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_markAsArtifact(pdf);
    checkerror(env);
}

/* CHAPTER 21. Redaction */

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_redactReset
  (JNIEnv *env, jobject jobj)
{
    cpdf_redactReset();
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XredactSetSpecs
  (JNIEnv *env, jobject jobj, jbyteArray t, jbyteArray i, jbyteArray ii, jbyteArray v, jbyteArray a)
{
    char *text = getString(env, t);
    char *images = getString(env, i);
    char *inline_images = getString(env, ii);
    char *vectors = getString(env, v);
    char *annotations = getString(env, a);
    cpdf_redactSetSpecs(text, images, inline_images, vectors, annotations);
    free(text);
    free(images);
    free(inline_images);
    free(vectors);
    free(annotations);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XredactSetLinkSpecs
  (JNIEnv *env, jobject jobj, jbyteArray s, jbyteArray s2, jbyteArray s3)
{
    char *str = getString(env, s);
    char *str2 = getString(env, s2);
    char *str3 = getString(env, s3);
    cpdf_redactSetLinkSpecs(str, str2, str3);
    free(str);
    free(str2);
    free(str3);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_redactSetAppearance
  (JNIEnv *env, jobject jobj, jboolean show, jdouble r, jdouble g, jdouble b, jboolean outline, jdouble opacity, jdouble linewidth, jboolean underneath)
{
    cpdf_redactSetAppearance(show, r, g, b, outline, opacity, linewidth, underneath);
    checkerror(env);
}

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_redactSetInvert
  (JNIEnv *env, jobject jobj, jboolean b)
{
    cpdf_redactSetInvert(b);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_redactSetApplyAppearance
  (JNIEnv *env, jobject jobj, jboolean b)
{
    cpdf_redactSetApplyAppearance(b);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_redactSetSanitize
  (JNIEnv *env, jobject jobj, jboolean b)
{
    cpdf_redactSetSanitize(b);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XredactPages
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_redactPages(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XredactShape
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jbyteArray s2)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    char *str2 = getString(env, s2);
    cpdf_redactShape(pdf, str, str2);
    free(str);
    free(str2);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XredactApply
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_redactApply(pdf, str);
    free(str);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XredactApplyType
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jbyteArray s2)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    char *str2 = getString(env, s2);
    cpdf_redactApplyType(pdf, str, str2);
    free(str);
    free(str2);
    checkerror(env);
}
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_XshowBoundingBoxes
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_showBoundingBoxes(pdf, str);
    free(str);
    checkerror(env);
}
