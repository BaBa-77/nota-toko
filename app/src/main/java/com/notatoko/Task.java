package com.notatoko;

/** Pekerjaan yang menghasilkan nilai (pengganti java.util.function.Supplier). */
interface Task<T> {
    T get();
}
