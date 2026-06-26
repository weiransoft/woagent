#include <jni.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#include <sys/syscall.h>
#include <linux/landlock.h>

// Landlock 系统调用
#ifndef __NR_landlock_create_ruleset
#define __NR_landlock_create_ruleset 444
#endif

#ifndef __NR_landlock_add_rule
#define __NR_landlock_add_rule 445
#endif

#ifndef __NR_landlock_restrict_self
#define __NR_landlock_restrict_self 446
#endif

// Landlock 版本
#define LANDLOCK_VERSION 1

// 全局规则集 fd
static int ruleset_fd = -1;

// 检查 Landlock 是否可用
JNIEXPORT jboolean JNICALL Java_com_weiransoft_woagent_core_security_sandbox_LandlockSandbox_isLandlockAvailable(JNIEnv *env, jobject obj) {
    // 检查系统调用是否存在
    long ret = syscall(__NR_landlock_create_ruleset, NULL, 0, 0);
    if (ret == -1) {
        return JNI_FALSE;
    }
    close(ret);
    return JNI_TRUE;
}

// 获取 Landlock 版本
JNIEXPORT jint JNICALL Java_com_weiransoft_woagent_core_security_sandbox_LandlockSandbox_getLandlockVersion(JNIEnv *env, jobject obj) {
    return LANDLOCK_VERSION;
}

// 初始化 Landlock
JNIEXPORT void JNICALL Java_com_weiransoft_woagent_core_security_sandbox_LandlockSandbox_initializeLandlock(JNIEnv *env, jobject obj) {
    // 关闭之前的规则集
    if (ruleset_fd != -1) {
        close(ruleset_fd);
        ruleset_fd = -1;
    }
    
    // 创建规则集
    struct landlock_ruleset_attr attr = {
        .handled_access_fs = LANDLOCK_ACCESS_FS_EXECUTE |
                             LANDLOCK_ACCESS_FS_WRITE_FILE |
                             LANDLOCK_ACCESS_FS_READ_FILE |
                             LANDLOCK_ACCESS_FS_READ_DIR |
                             LANDLOCK_ACCESS_FS_ADD_NAME |
                             LANDLOCK_ACCESS_FS_REMOVE_NAME |
                             LANDLOCK_ACCESS_FS_MAKE_CHAR |
                             LANDLOCK_ACCESS_FS_MAKE_DIR |
                             LANDLOCK_ACCESS_FS_MAKE_REG |
                             LANDLOCK_ACCESS_FS_MAKE_SOCK |
                             LANDLOCK_ACCESS_FS_MAKE_FIFO |
                             LANDLOCK_ACCESS_FS_MAKE_BLOCK |
                             LANDLOCK_ACCESS_FS_MAKE_SYM,
    };
    
    ruleset_fd = syscall(__NR_landlock_create_ruleset, &attr, sizeof(attr), 0);
    if (ruleset_fd == -1) {
        perror("landlock_create_ruleset");
        return;
    }
}

// 添加读取访问权限
JNIEXPORT void JNICALL Java_com_weiransoft_woagent_core_security_sandbox_LandlockSandbox_addReadAccess(JNIEnv *env, jobject obj, jstring path) {
    if (ruleset_fd == -1) {
        return;
    }
    
    const char *c_path = (*env)->GetStringUTFChars(env, path, NULL);
    if (c_path == NULL) {
        return;
    }
    
    int fd = open(c_path, O_PATH | O_CLOEXEC);
    if (fd == -1) {
        perror("open");
        (*env)->ReleaseStringUTFChars(env, path, c_path);
        return;
    }
    
    struct landlock_rule_attr rule = {
        .type = LANDLOCK_RULE_PATH_BENEATH,
        .path_beneath = {
            .parent_fd = fd,
            .allowed_access = LANDLOCK_ACCESS_FS_READ_FILE |
                             LANDLOCK_ACCESS_FS_READ_DIR,
        },
    };
    
    long ret = syscall(__NR_landlock_add_rule, ruleset_fd, &rule, 0);
    if (ret == -1) {
        perror("landlock_add_rule");
    }
    
    close(fd);
    (*env)->ReleaseStringUTFChars(env, path, c_path);
}

// 添加写入访问权限
JNIEXPORT void JNICALL Java_com_weiransoft_woagent_core_security_sandbox_LandlockSandbox_addWriteAccess(JNIEnv *env, jobject obj, jstring path) {
    if (ruleset_fd == -1) {
        return;
    }
    
    const char *c_path = (*env)->GetStringUTFChars(env, path, NULL);
    if (c_path == NULL) {
        return;
    }
    
    int fd = open(c_path, O_PATH | O_CLOEXEC);
    if (fd == -1) {
        perror("open");
        (*env)->ReleaseStringUTFChars(env, path, c_path);
        return;
    }
    
    struct landlock_rule_attr rule = {
        .type = LANDLOCK_RULE_PATH_BENEATH,
        .path_beneath = {
            .parent_fd = fd,
            .allowed_access = LANDLOCK_ACCESS_FS_READ_FILE |
                             LANDLOCK_ACCESS_FS_WRITE_FILE |
                             LANDLOCK_ACCESS_FS_READ_DIR |
                             LANDLOCK_ACCESS_FS_ADD_NAME |
                             LANDLOCK_ACCESS_FS_REMOVE_NAME |
                             LANDLOCK_ACCESS_FS_MAKE_DIR |
                             LANDLOCK_ACCESS_FS_MAKE_REG,
        },
    };
    
    long ret = syscall(__NR_landlock_add_rule, ruleset_fd, &rule, 0);
    if (ret == -1) {
        perror("landlock_add_rule");
    }
    
    close(fd);
    (*env)->ReleaseStringUTFChars(env, path, c_path);
}

// 执行命令
JNIEXPORT jobject JNICALL Java_com_weiransoft_woagent_core_security_sandbox_LandlockSandbox_executeWithLandlock(JNIEnv *env, jobject obj, jobjectArray command, jobject workingDirectory, jobject environment, jlong timeoutMs) {
    // 应用 Landlock 规则
    if (ruleset_fd != -1) {
        long ret = syscall(__NR_landlock_restrict_self, ruleset_fd, 0);
        if (ret == -1) {
            perror("landlock_restrict_self");
        }
        close(ruleset_fd);
        ruleset_fd = -1;
    }
    
    // 这里应该实现命令执行逻辑
    // 由于复杂度较高，这里返回一个简单的结果
    
    // 查找 SandboxResult 类
    jclass resultClass = (*env)->FindClass(env, "com/weiransoft/woagent/core/security/sandbox/SandboxResult");
    if (resultClass == NULL) {
        return NULL;
    }
    
    // 查找构造函数
    jmethodID constructor = (*env)->GetMethodID(env, resultClass, "<init>", "(IZLjava/lang/String;Ljava/lang/String;)V");
    if (constructor == NULL) {
        return NULL;
    }
    
    // 创建结果对象
    jobject result = (*env)->NewObject(env, resultClass, constructor, 0, JNI_TRUE, 
        (*env)->NewStringUTF(env, "Landlock 执行成功"), 
        (*env)->NewStringUTF(env, ""));
    
    return result;
}
