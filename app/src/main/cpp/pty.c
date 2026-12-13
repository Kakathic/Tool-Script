// PTY cho Terminal: mở cặp master/slave, fork, chạy lệnh trên slave. Chỉ có phần việc hệ thống mà Kotlin không làm được.
#define _GNU_SOURCE
#include <jni.h>
#include <errno.h>
#include <fcntl.h>
#include <signal.h>
#include <stdlib.h>
#include <string.h>
#include <sys/ioctl.h>
#include <sys/types.h>
#include <sys/wait.h>
#include <termios.h>
#include <unistd.h>

extern char **environ;
#define CLASS_ERR "java/io/IOException"

static void throw_io(JNIEnv *env, const char *msg) {
    jclass cls = (*env)->FindClass(env, CLASS_ERR);
    if (cls != NULL) (*env)->ThrowNew(env, cls, msg);
}

static char **to_c_array(JNIEnv *env, jobjectArray arr, int *count) {
    int n = arr == NULL ? 0 : (*env)->GetArrayLength(env, arr);
    char **out = (char **) calloc((size_t) n + 1, sizeof(char *));
    for (int i = 0; i < n; i++) {
        jstring s = (jstring) (*env)->GetObjectArrayElement(env, arr, i);
        const char *u = (*env)->GetStringUTFChars(env, s, NULL);
        out[i] = strdup(u);
        (*env)->ReleaseStringUTFChars(env, s, u);
        (*env)->DeleteLocalRef(env, s);
    }
    if (count != NULL) *count = n;
    return out;
}

static void free_c_array(char **a) {
    if (a == NULL) return;
    for (int i = 0; a[i] != NULL; i++) free(a[i]);
    free(a);
}

// Trả về [fd master, pid]. args[0] là chương trình (tìm theo PATH), env dạng "KEY=VALUE".
JNIEXPORT jintArray JNICALL
Java_com_tool_script_ui_terminal_emu_Pty_nativeOpen(JNIEnv *env, jclass clazz, jobjectArray args, jobjectArray envp,
                                                    jstring cwd, jint rows, jint cols) {
    int master = open("/dev/ptmx", O_RDWR | O_CLOEXEC);
    if (master < 0) { throw_io(env, "open /dev/ptmx"); return NULL; }
    char slave_name[64];
    if (grantpt(master) != 0 || unlockpt(master) != 0 || ptsname_r(master, slave_name, sizeof(slave_name)) != 0) {
        close(master);
        throw_io(env, "pty setup");
        return NULL;
    }

    // Chế độ UTF-8 để xóa lùi (Backspace) xóa đúng một ký tự nhiều byte.
    struct termios tio;
    if (tcgetattr(master, &tio) == 0) {
        tio.c_iflag |= IUTF8;
        tio.c_iflag &= ~(IXON | IXOFF);
        tcsetattr(master, TCSANOW, &tio);
    }
    struct winsize ws = {(unsigned short) rows, (unsigned short) cols, 0, 0};
    ioctl(master, TIOCSWINSZ, &ws);

    char **argv = to_c_array(env, args, NULL);
    char **envv = to_c_array(env, envp, NULL);
    const char *dir = cwd == NULL ? NULL : (*env)->GetStringUTFChars(env, cwd, NULL);

    pid_t pid = fork();
    if (pid < 0) {
        if (dir != NULL) (*env)->ReleaseStringUTFChars(env, cwd, dir);
        free_c_array(argv);
        free_c_array(envv);
        close(master);
        throw_io(env, "fork");
        return NULL;
    }
    if (pid == 0) {
        // Tiến trình con: lập phiên mới, slave làm terminal điều khiển và stdin/stdout/stderr.
        sigset_t none;
        sigemptyset(&none);
        sigprocmask(SIG_SETMASK, &none, NULL);
        signal(SIGHUP, SIG_DFL);
        signal(SIGINT, SIG_DFL);
        signal(SIGQUIT, SIG_DFL);
        signal(SIGPIPE, SIG_DFL);
        signal(SIGCHLD, SIG_DFL);
        setsid();
        int slave = open(slave_name, O_RDWR);
        if (slave < 0) _exit(127);
        ioctl(slave, TIOCSCTTY, 0);
        dup2(slave, 0);
        dup2(slave, 1);
        dup2(slave, 2);
        if (slave > 2) close(slave);
        close(master);
        // Đóng mọi fd thừa (từ app) để không rò sang shell.
        for (int fd = 3; fd < 1024; fd++) close(fd);
        if (dir != NULL && chdir(dir) != 0) chdir("/");
        environ = envv;
        execvp(argv[0], argv);
        _exit(127);
    }

    if (dir != NULL) (*env)->ReleaseStringUTFChars(env, cwd, dir);
    free_c_array(argv);
    free_c_array(envv);
    jint res[2] = {master, (jint) pid};
    jintArray out = (*env)->NewIntArray(env, 2);
    (*env)->SetIntArrayRegion(env, out, 0, 2, res);
    return out;
}

JNIEXPORT void JNICALL
Java_com_tool_script_ui_terminal_emu_Pty_nativeSetSize(JNIEnv *env, jclass clazz, jint fd, jint rows, jint cols) {
    struct winsize ws = {(unsigned short) rows, (unsigned short) cols, 0, 0};
    ioctl(fd, TIOCSWINSZ, &ws);
}

// Đọc tối đa len byte; trả -1 khi hết (tiến trình con đóng terminal hoặc fd đã đóng).
JNIEXPORT jint JNICALL
Java_com_tool_script_ui_terminal_emu_Pty_nativeRead(JNIEnv *env, jclass clazz, jint fd, jbyteArray buf, jint len) {
    jbyte *tmp = (jbyte *) malloc((size_t) len);
    if (tmp == NULL) return -1;
    ssize_t n;
    do { n = read(fd, tmp, (size_t) len); } while (n < 0 && errno == EINTR);
    if (n > 0) (*env)->SetByteArrayRegion(env, buf, 0, (jsize) n, tmp);
    free(tmp);
    return n > 0 ? (jint) n : -1;
}

JNIEXPORT jint JNICALL
Java_com_tool_script_ui_terminal_emu_Pty_nativeWrite(JNIEnv *env, jclass clazz, jint fd, jbyteArray buf, jint off, jint len) {
    jbyte *tmp = (*env)->GetByteArrayElements(env, buf, NULL);
    if (tmp == NULL) return -1;
    int done = 0;
    while (done < len) {
        ssize_t n = write(fd, tmp + off + done, (size_t) (len - done));
        if (n < 0) {
            if (errno == EINTR) continue;
            if (errno == EAGAIN) { usleep(1000); continue; }
            break;
        }
        done += (int) n;
    }
    (*env)->ReleaseByteArrayElements(env, buf, tmp, JNI_ABORT);
    return done;
}

// Chờ tiến trình con kết thúc; trả mã thoát (128 + số hiệu tín hiệu nếu bị tín hiệu giết).
JNIEXPORT jint JNICALL
Java_com_tool_script_ui_terminal_emu_Pty_nativeWaitFor(JNIEnv *env, jclass clazz, jint pid) {
    int status = 0;
    pid_t r;
    do { r = waitpid((pid_t) pid, &status, 0); } while (r < 0 && errno == EINTR);
    if (r < 0) return -1;
    if (WIFEXITED(status)) return WEXITSTATUS(status);
    if (WIFSIGNALED(status)) return 128 + WTERMSIG(status);
    return -1;
}

// Gửi tín hiệu tới cả nhóm tiến trình của phiên (tiến trình con đã setsid nên pid = pgid).
JNIEXPORT void JNICALL
Java_com_tool_script_ui_terminal_emu_Pty_nativeSignal(JNIEnv *env, jclass clazz, jint pid, jint sig) {
    if (kill(-(pid_t) pid, sig) != 0) kill((pid_t) pid, sig);
}

JNIEXPORT void JNICALL
Java_com_tool_script_ui_terminal_emu_Pty_nativeClose(JNIEnv *env, jclass clazz, jint fd) {
    close(fd);
}
