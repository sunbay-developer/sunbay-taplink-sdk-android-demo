package com.sunmi.tapro.taplink.demo.model

import com.sunmi.tapro.taplink.demo.util.Constants

data class LanEndpoint(val ip: String = "", val port: String = Constants.DEFAULT_LAN_PORT.toString()) {
    fun isValidPort() = port.toIntOrNull() in 1..65535
}
