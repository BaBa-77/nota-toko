package com.notatoko;

/** Menerima hasil (pengganti java.util.function.Consumer). */
interface Callback<T> {
    void accept(T value);
}
