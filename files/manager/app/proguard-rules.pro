# Protobuf
-shrinkunusedprotofields

# Commons-compress
-dontwarn com.github.luben.zstd.**

# Shizuku 13.1.5：newProcess 是 private static 隐藏 API，
# 本 App 通过反射调用它执行 shell；不加保活会被 R8 当作未使用私有方法裁掉，
# 导致「已授权但温度/GPU 节点读不到」。
-keepclassmembers class rikka.shizuku.Shizuku {
    private static rikka.shizuku.ShizukuRemoteProcess newProcess(java.lang.String[], java.lang.String[], java.lang.String);
}
-keep class rikka.shizuku.ShizukuRemoteProcess { *; }
