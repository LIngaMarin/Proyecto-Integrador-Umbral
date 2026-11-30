package com.umbral.umbral_backend.service

import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Profile
import org.springframework.core.io.ClassPathResource
import org.springframework.jdbc.core.ConnectionCallback
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

@Component
@Profile("integrado")
@ConditionalOnProperty(name = ["umbral.demo.cargar-banco"], havingValue = "true")
class BancoDemoIntegrado(private val jdbc: JdbcTemplate) : ApplicationRunner {
    @Transactional
    override fun run(args: ApplicationArguments) {
        jdbc.execute(ConnectionCallback { connection ->
            // Serializa la carga si dos instancias de la demo arrancan a la vez.
            connection.prepareStatement("SELECT pg_advisory_xact_lock(914421011)").use { it.execute() }
            ResourceDatabasePopulator(ClassPathResource("demo/practicas-demo-postgresql.sql"))
                .apply { setSqlScriptEncoding("UTF-8") }
                .populate(connection)
        })
    }
}
