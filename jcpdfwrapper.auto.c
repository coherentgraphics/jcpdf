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

/* __AUTODEF unit->unit
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj)
{
    cpdf_#();
    checkerror(env);
}
*/

/* __AUTODEF unit->string
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj)
{
    char *result = cpdf_#();
    if (checkerror(env)) return NULL;
    return makeString(env, result);
}
*/

/* __AUTODEF bool->unit
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jboolean b)
{
    cpdf_#(b);
    checkerror(env);
}
*/

/* __AUTODEF int->unit
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jint i)
{
    cpdf_#(i);
    checkerror(env);
}
*/

/* __AUTODEF double->unit
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jdouble a)
{
    cpdf_#(a);
    checkerror(env);
}
*/

/* __AUTODEF double->double->unit
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jdouble a, jdouble b)
{
    cpdf_#(a, b);
    checkerror(env);
}
*/

/* __AUTODEF 3doubles->unit
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jdouble a, jdouble b, jdouble c)
{
    cpdf_#(a, b, c);
    checkerror(env);
}
*/

/* __AUTODEF 4doubles->unit
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jdouble a, jdouble b, jdouble c, jdouble d)
{
    cpdf_#(a, b, c, d);
    checkerror(env);
}
*/

/* __AUTODEF 6doubles->unit
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jdouble a, jdouble b, jdouble c, jdouble d, jdouble e, jdouble f)
{
    cpdf_#(a, b, c, d, e, f);
    checkerror(env);
}
*/

/* __AUTODEF double->double
JNIEXPORT jdouble JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jdouble f)
{
    jdouble result = cpdf_#(f);
    checkerror(env);
    return result;
}
*/

/* __AUTODEF string->unit
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jbyteArray s)
{
    char *str = getString(env, s);
    cpdf_#(str);
    free(str);
    checkerror(env);
}
*/

/* __AUTODEF string->string->unit
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jbyteArray s, jbyteArray s2)
{
    char *str = getString(env, s);
    char *str2 = getString(env, s2);
    cpdf_#(str, str2);
    free(str);
    free(str2);
    checkerror(env);
}
*/

/* __AUTODEF string->string->string->unit
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jbyteArray s, jbyteArray s2, jbyteArray s3)
{
    char *str = getString(env, s);
    char *str2 = getString(env, s2);
    char *str3 = getString(env, s3);
    cpdf_#(str, str2, str3);
    free(str);
    free(str2);
    free(str3);
    checkerror(env);
}
*/

/* __AUTODEF string->data->unit
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jbyteArray s, jbyteArray data)
{
    char *str = getString(env, s);
    int len;
    void *memory = getData(env, data, &len);
    cpdf_#(str, memory, len);
    free(str);
    free(memory);
    checkerror(env);
}
*/

/* __AUTODEF string->retained->unit
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jbyteArray s, jbyteArray data)
{
    char *str = getString(env, s);
    int len;
    void *memory = getRetainedData(env, data, &len);
    cpdf_#(str, memory, len);
    free(str);
    checkerror(env);
}
*/

/* __AUTODEF string->bool
JNIEXPORT jboolean JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jbyteArray s)
{
    char *str = getString(env, s);
    int result = cpdf_#(str);
    free(str);
    checkerror(env);
    return result != 0;
}
*/

/* __AUTODEF string->int
JNIEXPORT jint JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jbyteArray s)
{
    char *str = getString(env, s);
    int result = cpdf_#(str);
    free(str);
    checkerror(env);
    return result;
}
*/

/* __AUTODEF string->string->int
JNIEXPORT jint JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jbyteArray s, jbyteArray s2)
{
    char *str = getString(env, s);
    char *str2 = getString(env, s2);
    int result = cpdf_#(str, str2);
    free(str);
    free(str2);
    checkerror(env);
    return result;
}
*/

/* __AUTODEF string->pdf
JNIEXPORT jobject JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jbyteArray s)
{
    char *str = getString(env, s);
    int result = cpdf_#(str);
    free(str);
    if (checkerror(env)) return NULL;
    return makePDF(env, jobj, result);
}
*/

/* __AUTODEF string->string->pdf
JNIEXPORT jobject JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jbyteArray s, jbyteArray s2)
{
    char *str = getString(env, s);
    char *str2 = getString(env, s2);
    int result = cpdf_#(str, str2);
    free(str);
    free(str2);
    if (checkerror(env)) return NULL;
    return makePDF(env, jobj, result);
}
*/

/* __AUTODEF data->pdf
JNIEXPORT jobject JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jbyteArray data)
{
    int len;
    void *memory = getData(env, data, &len);
    int result = cpdf_#(memory, len);
    free(memory);
    if (checkerror(env)) return NULL;
    return makePDF(env, jobj, result);
}
*/

/* __AUTODEF int->int->pdf
JNIEXPORT jobject JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jint a, jint b)
{
    int result = cpdf_#(a, b);
    if (checkerror(env)) return NULL;
    return makePDF(env, jobj, result);
}
*/

/* __AUTODEF pdf->unit
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_#(pdf);
    checkerror(env);
}
*/

/* __AUTODEF pdf->int
JNIEXPORT jint JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int result = cpdf_#(pdf);
    checkerror(env);
    return result;
}
*/

/* __AUTODEF pdf->bool
JNIEXPORT jboolean JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int result = cpdf_#(pdf);
    checkerror(env);
    return result != 0;
}
*/

/* __AUTODEF pdf->string
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    char *result = cpdf_#(pdf);
    if (checkerror(env)) return NULL;
    return makeString(env, result);
}
*/

/* __AUTODEF pdf->strings
JNIEXPORT jobjectArray JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int n = 0;
    char **strs = cpdf_#(pdf, &n);
    if (checkerror(env)) return NULL;
    jobjectArray result = makeStrings(env, strs, n);
    cpdf_free(strs);
    return result;
}
*/

/* __AUTODEF pdf->buffer
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jobject opdf)
{
    int pdf = getPDF(env, jobj, opdf);
    int len = 0;
    void *data = cpdf_#(pdf, &len);
    if (checkerror(env)) return NULL;
    return makeBuffer(env, data, len);
}
*/

/* __AUTODEF pdf->bool->buffer
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jobject opdf, jboolean b)
{
    int pdf = getPDF(env, jobj, opdf);
    int len = 0;
    void *data = cpdf_#(pdf, b, &len);
    if (checkerror(env)) return NULL;
    return makeBuffer(env, data, len);
}
*/

/* __AUTODEF pdf->string->buffer
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    int len = 0;
    void *data = cpdf_#(pdf, str, &len);
    free(str);
    if (checkerror(env)) return NULL;
    return makeBuffer(env, data, len);
}
*/

/* __AUTODEF pdf->int->unit
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jobject opdf, jint i)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_#(pdf, i);
    checkerror(env);
}
*/

/* __AUTODEF pdf->int->int->unit
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jobject opdf, jint i, jint j)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_#(pdf, i, j);
    checkerror(env);
}
*/

/* __AUTODEF pdf->int->int
JNIEXPORT jint JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jobject opdf, jint i)
{
    int pdf = getPDF(env, jobj, opdf);
    int result = cpdf_#(pdf, i);
    checkerror(env);
    return result;
}
*/

/* __AUTODEF pdf->int->string
JNIEXPORT jbyteArray JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jobject opdf, jint i)
{
    int pdf = getPDF(env, jobj, opdf);
    char *result = cpdf_#(pdf, i);
    if (checkerror(env)) return NULL;
    return makeString(env, result);
}
*/

/* __AUTODEF pdf->int->write4
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jobject opdf, jint pagenumber, jdoubleArray data)
{
    int pdf = getPDF(env, jobj, opdf);
    double r[4] = {0.0, 0.0, 0.0, 0.0};
    cpdf_#(pdf, pagenumber, &r[0], &r[1], &r[2], &r[3]);
    if (checkerror(env)) return;
    (*env)->SetDoubleArrayRegion(env, data, 0, 4, r);
}
*/

/* __AUTODEF pdf->bool->unit
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jobject opdf, jboolean b)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_#(pdf, b);
    checkerror(env);
}
*/

/* __AUTODEF pdf->data->unit
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray data)
{
    int pdf = getPDF(env, jobj, opdf);
    int len;
    void *memory = getData(env, data, &len);
    cpdf_#(pdf, memory, len);
    free(memory);
    checkerror(env);
}
*/

/* __AUTODEF pdf->pdf->unit
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jobject opdf, jobject opdf2)
{
    int pdf = getPDF(env, jobj, opdf);
    int pdf2 = getPDF(env, jobj, opdf2);
    cpdf_#(pdf, pdf2);
    checkerror(env);
}
*/

/* __AUTODEF pdf->pdf->string->unit
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jobject opdf, jobject opdf2, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    int pdf2 = getPDF(env, jobj, opdf2);
    char *str = getString(env, s);
    cpdf_#(pdf, pdf2, str);
    free(str);
    checkerror(env);
}
*/

/* __AUTODEF pdf->string->unit
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_#(pdf, str);
    free(str);
    checkerror(env);
}
*/

/* __AUTODEF pdf->string->pdf
JNIEXPORT jobject JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    int result = cpdf_#(pdf, str);
    free(str);
    if (checkerror(env)) return NULL;
    return makePDF(env, jobj, result);
}
*/

/* __AUTODEF pdf->string->string->unit
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jbyteArray s2)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    char *str2 = getString(env, s2);
    cpdf_#(pdf, str, str2);
    free(str);
    free(str2);
    checkerror(env);
}
*/

/* __AUTODEF pdf->string->string->string->unit
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jbyteArray s2, jbyteArray s3)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    char *str2 = getString(env, s2);
    char *str3 = getString(env, s3);
    cpdf_#(pdf, str, str2, str3);
    free(str);
    free(str2);
    free(str3);
    checkerror(env);
}
*/

/* __AUTODEF pdf->string->string->double->unit
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jbyteArray s2, jdouble d)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    char *str2 = getString(env, s2);
    cpdf_#(pdf, str, str2, d);
    free(str);
    free(str2);
    checkerror(env);
}
*/

/* __AUTODEF pdf->string->int->unit
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jint i)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_#(pdf, str, i);
    free(str);
    checkerror(env);
}
*/

/* __AUTODEF pdf->string->bool->unit
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jboolean b)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_#(pdf, str, b);
    free(str);
    checkerror(env);
}
*/

/* __AUTODEF pdf->string->double->unit
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jdouble d)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_#(pdf, str, d);
    free(str);
    checkerror(env);
}
*/

/* __AUTODEF pdf->string->bool->double->unit
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jboolean b, jdouble d)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_#(pdf, str, b, d);
    free(str);
    checkerror(env);
}
*/

/* __AUTODEF pdf->string->double->double->unit
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jdouble a, jdouble b)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_#(pdf, str, a, b);
    free(str);
    checkerror(env);
}
*/

/* __AUTODEF pdf->string->4doubles->unit
JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_~
  (JNIEnv *env, jobject jobj, jobject opdf, jbyteArray s, jdouble a, jdouble b, jdouble c, jdouble d)
{
    int pdf = getPDF(env, jobj, opdf);
    char *str = getString(env, s);
    cpdf_#(pdf, str, a, b, c, d);
    free(str);
    checkerror(env);
}
*/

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

/* __AUTO Xversion unit->string */
/* __AUTO setFast unit->unit */
/* __AUTO setSlow unit->unit */
/* __AUTO embedStd14 bool->unit */
/* __AUTO XembedStd14Dir string->unit */
/* __AUTO setProcessStructTrees bool->unit */
/* __AUTO onExit unit->unit */

/* CHAPTER 1. Basics */

/* __AUTO XfromFile string->string->pdf */
/* __AUTO XfromFileLazy string->string->pdf */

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

/* __AUTO replacePdf pdf->pdf->unit */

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

/* __AUTO ptOfCm double->double */
/* __AUTO ptOfMm double->double */
/* __AUTO ptOfIn double->double */
/* __AUTO cmOfPt double->double */
/* __AUTO mmOfPt double->double */
/* __AUTO inOfPt double->double */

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

/* __AUTO XvalidatePagespec string->bool */
/* __AUTO pages pdf->int */
/* __AUTO XpagesFast string->string->int */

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

/* __AUTO isEncrypted pdf->bool */
/* __AUTO XdecryptPdf pdf->string->unit */
/* __AUTO XdecryptPdfOwner pdf->string->unit */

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

/* __AUTO encryptionKind pdf->int */
/* __AUTO XnumberRevisions string->int */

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

/* __AUTO XsetToolPath string->string->unit */
/* __AUTO XloadFont string->string->unit */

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

/* __AUTO XselectPages pdf->string->pdf */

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

/* __AUTO XscalePages pdf->string->double->double->unit */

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

/* __AUTO XshiftContents pdf->string->double->double->unit */
/* __AUTO XshiftBoxes pdf->string->double->double->unit */
/* __AUTO Xrotate pdf->string->int->unit */
/* __AUTO XrotateBy pdf->string->int->unit */
/* __AUTO XrotateContents pdf->string->double->unit */
/* __AUTO Xupright pdf->string->unit */
/* __AUTO XhFlip pdf->string->unit */
/* __AUTO XvFlip pdf->string->unit */
/* __AUTO Xcrop pdf->string->4doubles->unit */
/* __AUTO XremoveCrop pdf->string->unit */
/* __AUTO XremoveTrim pdf->string->unit */
/* __AUTO XremoveArt pdf->string->unit */
/* __AUTO XremoveBleed pdf->string->unit */
/* __AUTO XtrimMarks pdf->string->unit */
/* __AUTO XshowBoxes pdf->string->unit */
/* __AUTO XhardBox pdf->string->string->unit */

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

/* __AUTO XcenterToFit pdf->string->double->double->unit */
/* __AUTO XcenterToFitPaper pdf->string->int->unit */
/* __AUTO Xstretch pdf->string->double->double->unit */

/* CHAPTER 5. Compression */

/* __AUTO compress pdf->unit */
/* __AUTO decompress pdf->unit */
/* __AUTO squeezeInMemory pdf->unit */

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

/* __AUTO getBookmarksJSON pdf->bool->buffer */
/* __AUTO setBookmarksJSON pdf->data->unit */
/* __AUTO bookmarksOpenToLevel pdf->int->unit */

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

/* __AUTO XstampOn pdf->pdf->string->unit */
/* __AUTO XstampUnder pdf->pdf->string->unit */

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

/* __AUTO XremoveText pdf->string->unit */
/* __AUTO XtextWidth string->string->int */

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

/* __AUTO XpadBefore pdf->string->unit */
/* __AUTO XpadAfter pdf->string->unit */
/* __AUTO padEvery pdf->int->unit */
/* __AUTO padMultiple pdf->int->unit */
/* __AUTO padMultipleBefore pdf->int->unit */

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

/* __AUTO XchopH pdf->string->bool->double->unit */
/* __AUTO XchopV pdf->string->bool->double->unit */
/* __AUTO twoUp pdf->unit */
/* __AUTO twoUpStack pdf->unit */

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

/* __AUTO XremoveAnnotations pdf->string->string->string->unit */
/* __AUTO setAnnotationsJSON pdf->data->unit */
/* __AUTO XflattenAnnotations pdf->string->string->string->unit */
/* __AUTO XcopyAnnotations pdf->pdf->string->unit */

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

/* __AUTO XisLinearized string->bool */
/* __AUTO hasObjectStreams pdf->bool */
/* __AUTO Xid1 pdf->string */
/* __AUTO Xid2 pdf->string */
/* __AUTO hasAcroForm pdf->bool */
/* __AUTO XgetSubformats pdf->strings */
/* __AUTO getVersion pdf->int */
/* __AUTO getMajorVersion pdf->int */
/* __AUTO XgetTitle pdf->string */
/* __AUTO XgetAuthor pdf->string */
/* __AUTO XgetSubject pdf->string */
/* __AUTO XgetKeywords pdf->string */
/* __AUTO XgetCreator pdf->string */
/* __AUTO XgetProducer pdf->string */
/* __AUTO XgetCreationDate pdf->string */
/* __AUTO XgetModificationDate pdf->string */
/* __AUTO XgetTitleXMP pdf->string */
/* __AUTO XgetAuthorXMP pdf->string */
/* __AUTO XgetSubjectXMP pdf->string */
/* __AUTO XgetKeywordsXMP pdf->string */
/* __AUTO XgetCreatorXMP pdf->string */
/* __AUTO XgetProducerXMP pdf->string */
/* __AUTO XgetCreationDateXMP pdf->string */
/* __AUTO XgetModificationDateXMP pdf->string */
/* __AUTO XsetTitle pdf->string->unit */
/* __AUTO XsetAuthor pdf->string->unit */
/* __AUTO XsetSubject pdf->string->unit */
/* __AUTO XsetKeywords pdf->string->unit */
/* __AUTO XsetCreator pdf->string->unit */
/* __AUTO XsetProducer pdf->string->unit */
/* __AUTO XsetCreationDate pdf->string->unit */
/* __AUTO XsetModificationDate pdf->string->unit */
/* __AUTO XsetTitleXMP pdf->string->unit */
/* __AUTO XsetAuthorXMP pdf->string->unit */
/* __AUTO XsetSubjectXMP pdf->string->unit */
/* __AUTO XsetKeywordsXMP pdf->string->unit */
/* __AUTO XsetCreatorXMP pdf->string->unit */
/* __AUTO XsetProducerXMP pdf->string->unit */
/* __AUTO XsetCreationDateXMP pdf->string->unit */
/* __AUTO XsetModificationDateXMP pdf->string->unit */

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

/* __AUTO getPageRotation pdf->int->int */
/* __AUTO numAnnots pdf->int->int */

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

/* __AUTO getMediaBox pdf->int->write4 */
/* __AUTO getCropBox pdf->int->write4 */
/* __AUTO getTrimBox pdf->int->write4 */
/* __AUTO getArtBox pdf->int->write4 */
/* __AUTO getBleedBox pdf->int->write4 */
/* __AUTO XsetMediabox pdf->string->4doubles->unit */
/* __AUTO XsetCropBox pdf->string->4doubles->unit */
/* __AUTO XsetTrimBox pdf->string->4doubles->unit */
/* __AUTO XsetArtBox pdf->string->4doubles->unit */
/* __AUTO XsetBleedBox pdf->string->4doubles->unit */
/* __AUTO pageInfoJSON pdf->buffer */
/* __AUTO markTrapped pdf->unit */
/* __AUTO markUntrapped pdf->unit */
/* __AUTO markTrappedXMP pdf->unit */
/* __AUTO markUntrappedXMP pdf->unit */
/* __AUTO setPageLayout pdf->int->unit */
/* __AUTO getPageLayout pdf->int */
/* __AUTO setPageMode pdf->int->unit */
/* __AUTO getPageMode pdf->int */
/* __AUTO hideToolbar pdf->bool->unit */
/* __AUTO getHideToolbar pdf->bool */
/* __AUTO hideMenubar pdf->bool->unit */
/* __AUTO getHideMenubar pdf->bool */
/* __AUTO hideWindowUi pdf->bool->unit */
/* __AUTO getHideWindowUi pdf->bool */
/* __AUTO fitWindow pdf->bool->unit */
/* __AUTO getFitWindow pdf->bool */
/* __AUTO centerWindow pdf->bool->unit */
/* __AUTO getCenterWindow pdf->bool */
/* __AUTO displayDocTitle pdf->bool->unit */
/* __AUTO getDisplayDocTitle pdf->bool */
/* __AUTO nonFullScreenPageMode pdf->int->unit */
/* __AUTO getNonFullScreenPageMode pdf->int */

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_openAtPage
  (JNIEnv *env, jobject jobj, jobject opdf, jboolean fit, jint pagenumber)
{
    int pdf = getPDF(env, jobj, opdf);
    cpdf_openAtPage(pdf, fit, pagenumber);
    checkerror(env);
}

/* __AUTO XopenAtPageCustom pdf->string->unit */
/* __AUTO XsetMetadataFromFile pdf->string->unit */
/* __AUTO setMetadataFromByteArray pdf->data->unit */
/* __AUTO getMetadata pdf->buffer */
/* __AUTO removeMetadata pdf->unit */
/* __AUTO createMetadata pdf->unit */
/* __AUTO XsetMetadataDate pdf->string->unit */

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

/* __AUTO removePageLabels pdf->unit */
/* __AUTO XgetPageLabelStringForPage pdf->int->string */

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

/* __AUTO XsetLanguage pdf->string->unit */
/* __AUTO XgetLanguage pdf->string */
/* __AUTO removeAllMetadata pdf->unit */
/* __AUTO addPageLabelsJSON pdf->data->unit */
/* __AUTO signatureInfoJSON pdf->buffer */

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

/* __AUTO removeAttachedFiles pdf->unit */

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

/* __AUTO attachmentsJSON pdf->bool->buffer */
/* __AUTO addAttachmentsJSON pdf->data->unit */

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

/* __AUTO imagesJSON pdf->bool->buffer */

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

/* __AUTO Xrasterize pdf->string->string->double->unit */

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

/* __AUTO fontsJSON pdf->buffer */
/* __AUTO removeFonts pdf->unit */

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

/* __AUTO XembedMissingFonts string->string->unit */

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

/* __AUTO JSONUTF8 bool->unit */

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

/* __AUTO XfromJSON string->pdf */
/* __AUTO fromJSONMemory data->pdf */
/* __AUTO XpageContentJSON pdf->string->buffer */

/* CHAPTER 16. Optional Content Groups */

/* __AUTO XgetOCGList pdf->strings */
/* __AUTO XOCGRename pdf->string->string->unit */
/* __AUTO OCGOrderAll pdf->unit */
/* __AUTO OCGRemove pdf->unit */
/* __AUTO XOCGReplace pdf->string->unit */
/* __AUTO OCGCoalesce pdf->unit */

/* CHAPTER 17. Creating New PDFs */

JNIEXPORT jobject JNICALL Java_com_coherentpdf_Jcpdf_blankDocument
  (JNIEnv *env, jobject jobj, jdouble w, jdouble h, jint pages)
{
    int result = cpdf_blankDocument(w, h, pages);
    if (checkerror(env)) return NULL;
    return makePDF(env, jobj, result);
}

/* __AUTO blankDocumentPaper int->int->pdf */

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

/* __AUTO XfromPNG string->pdf */
/* __AUTO fromPNGMemory data->pdf */
/* __AUTO XfromJPEG string->pdf */
/* __AUTO fromJPEGMemory data->pdf */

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

/* __AUTO drawBegin unit->unit */
/* __AUTO XdrawEnd pdf->string->unit */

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

/* __AUTO drawRect 4doubles->unit */
/* __AUTO drawTo double->double->unit */
/* __AUTO drawLine double->double->unit */
/* __AUTO drawBez 6doubles->unit */
/* __AUTO drawBez23 4doubles->unit */
/* __AUTO drawBez13 4doubles->unit */
/* __AUTO drawCircle 3doubles->unit */
/* __AUTO drawStroke unit->unit */
/* __AUTO drawFill unit->unit */
/* __AUTO drawFillEo unit->unit */
/* __AUTO drawStrokeFill unit->unit */
/* __AUTO drawStrokeFillEo unit->unit */
/* __AUTO drawClose unit->unit */
/* __AUTO drawClip unit->unit */
/* __AUTO drawClipEo unit->unit */
/* __AUTO drawStrokeColGrey double->unit */
/* __AUTO drawStrokeColRGB 3doubles->unit */
/* __AUTO drawStrokeColCYMK 4doubles->unit */
/* __AUTO drawFillColGrey double->unit */
/* __AUTO drawFillColRGB 3doubles->unit */
/* __AUTO drawFillColCYMK 4doubles->unit */
/* __AUTO drawThick double->unit */
/* __AUTO drawCap int->unit */
/* __AUTO drawJoin int->unit */
/* __AUTO drawMiter double->unit */
/* __AUTO XdrawDash string->unit */
/* __AUTO drawPush unit->unit */
/* __AUTO drawPop unit->unit */
/* __AUTO drawMatrix 6doubles->unit */
/* __AUTO drawMTrans double->double->unit */
/* __AUTO drawMRot 3doubles->unit */
/* __AUTO drawMScale 4doubles->unit */
/* __AUTO drawMShearX 3doubles->unit */
/* __AUTO drawMShearY 3doubles->unit */
/* __AUTO drawXObjBBox 4doubles->unit */
/* __AUTO XdrawXObj string->unit */
/* __AUTO drawEndXObj unit->unit */
/* __AUTO XdrawUse string->unit */
/* __AUTO XdrawJPEG string->string->unit */
/* __AUTO XdrawJPEGMemory string->retained->unit */
/* __AUTO XdrawPNG string->string->unit */
/* __AUTO XdrawPNGMemory string->retained->unit */
/* __AUTO XdrawImage string->unit */
/* __AUTO drawFillOpacity double->unit */
/* __AUTO drawStrokeOpacity double->unit */
/* __AUTO drawBT unit->unit */
/* __AUTO drawET unit->unit */
/* __AUTO XdrawFont string->unit */
/* __AUTO drawFontSize double->unit */
/* __AUTO XdrawText string->unit */
/* __AUTO XdrawSText string->unit */
/* __AUTO drawLeading double->unit */
/* __AUTO drawCharSpace double->unit */
/* __AUTO drawWordSpace double->unit */
/* __AUTO drawTextScale double->unit */
/* __AUTO drawRenderMode int->unit */
/* __AUTO drawRise double->unit */
/* __AUTO drawNL unit->unit */
/* __AUTO drawNewPage unit->unit */

/* CHAPTER 19. Miscellaneous */

/* __AUTO Xdraft pdf->string->bool->unit */
/* __AUTO XremoveAllText pdf->string->unit */
/* __AUTO XblackText pdf->string->unit */
/* __AUTO XblackLines pdf->string->unit */
/* __AUTO XblackFills pdf->string->unit */
/* __AUTO XrevealText pdf->string->unit */
/* __AUTO XgetSpotColours pdf->strings */
/* __AUTO XthinLines pdf->string->double->unit */
/* __AUTO copyId pdf->pdf->unit */
/* __AUTO removeId pdf->unit */
/* __AUTO setVersion pdf->int->unit */
/* __AUTO setFullVersion pdf->int->int->unit */
/* __AUTO XremoveDictEntry pdf->string->unit */
/* __AUTO XremoveDictEntrySearch pdf->string->string->unit */
/* __AUTO XreplaceDictEntry pdf->string->string->unit */
/* __AUTO XreplaceDictEntrySearch pdf->string->string->string->unit */
/* __AUTO XgetDictEntries pdf->string->buffer */
/* __AUTO XremoveClipping pdf->string->unit */
/* __AUTO removeJavaScript pdf->unit */
/* __AUTO removeArticleThreads pdf->unit */
/* __AUTO removePagePiece pdf->unit */
/* __AUTO removeSearchIndex pdf->unit */
/* __AUTO removeOutputIntents pdf->unit */
/* __AUTO removeWebCapture pdf->unit */
/* __AUTO removeProcsets pdf->unit */
/* __AUTO removeAcroForm pdf->unit */
/* __AUTO removeThumbnails pdf->unit */
/* __AUTO removePageComments pdf->unit */
/* __AUTO containsJavaScript pdf->bool */
/* __AUTO sanitize pdf->unit */
/* __AUTO XremoveMarkedContent pdf->string->unit */
/* __AUTO XgetObjJSON pdf->string->buffer */
/* __AUTO XreplaceObj pdf->string->string->unit */
/* __AUTO XremoveObj pdf->string->unit */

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

/* __AUTO XreplaceStream pdf->string->string->unit */

/* CHAPTER 20. Accessibility (PDF/UA) */

/* __AUTO XverifyJSON pdf->string->buffer */
/* __AUTO markAs pdf->int->unit */
/* __AUTO removeMark pdf->unit */
/* __AUTO extractStructTree pdf->buffer */
/* __AUTO replaceStructTree pdf->data->unit */
/* __AUTO removeStructTree pdf->unit */
/* __AUTO markAsArtifact pdf->unit */

/* CHAPTER 21. Redaction */

/* __AUTO redactReset unit->unit */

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

/* __AUTO XredactSetLinkSpecs string->string->string->unit */

JNIEXPORT void JNICALL Java_com_coherentpdf_Jcpdf_redactSetAppearance
  (JNIEnv *env, jobject jobj, jboolean show, jdouble r, jdouble g, jdouble b, jboolean outline, jdouble opacity, jdouble linewidth, jboolean underneath)
{
    cpdf_redactSetAppearance(show, r, g, b, outline, opacity, linewidth, underneath);
    checkerror(env);
}

/* __AUTO redactSetInvert bool->unit */
/* __AUTO redactSetApplyAppearance bool->unit */
/* __AUTO redactSetSanitize bool->unit */
/* __AUTO XredactPages pdf->string->unit */
/* __AUTO XredactShape pdf->string->string->unit */
/* __AUTO XredactApply pdf->string->unit */
/* __AUTO XredactApplyType pdf->string->string->unit */
/* __AUTO XshowBoundingBoxes pdf->string->unit */
