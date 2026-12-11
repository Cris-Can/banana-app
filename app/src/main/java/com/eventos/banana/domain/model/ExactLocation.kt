package com.eventos.banana.domain.model

import android.os.Parcel
import android.os.Parcelable

data class ExactLocation(
    val latitude: Double,
    val longitude: Double,
    val address: String,
    val commune: String = "",
    val region: String = "",
    val country: String = ""
) : Parcelable {
    constructor(parcel: Parcel) : this(
        parcel.readDouble(),
        parcel.readDouble(),
        parcel.readString() ?: "",
        parcel.readString() ?: "",
        parcel.readString() ?: "",
        parcel.readString() ?: ""
    )

    override fun writeToParcel(parcel: Parcel, flags: Int) {
        parcel.writeDouble(latitude)
        parcel.writeDouble(longitude)
        parcel.writeString(address)
        parcel.writeString(commune)
        parcel.writeString(region)
        parcel.writeString(country)
    }

    override fun describeContents(): Int = 0

    companion object CREATOR : Parcelable.Creator<ExactLocation> {
        override fun createFromParcel(parcel: Parcel): ExactLocation = ExactLocation(parcel)
        override fun newArray(size: Int): Array<ExactLocation?> = arrayOfNulls(size)
    }
}
