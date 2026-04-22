data class ExamConfig(
    val urlUjian: String,
    val tokenKeluar: String,
    val minStayTime: Int = 0,
    val namaUjian: String,
    val namaSekolah: String,
    val namaFile: String,
    val hapusCache: Boolean
)
