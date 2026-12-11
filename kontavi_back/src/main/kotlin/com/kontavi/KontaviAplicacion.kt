package com.kontavi

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class KontaviAplicacion

fun main(args: Array<String>) {
    runApplication<KontaviAplicacion>(*args)
}
