package io.github.sob1234509876.oc.server.configuration;

import com.mongodb.client.MongoClient;
import io.github.sob1234509876.oc.server.api.command.OcServerApiCommandDao;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiBuildingDao;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiEntityDao;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiPortalDocDao;
import io.github.sob1234509876.oc.server.api.instruction.OcServerApiInstructionDao;
import io.github.sob1234509876.oc.server.api.player.OcServerApiPlayerDao;
import io.github.sob1234509876.oc.server.api.world.OcServerApiWorldDao;
import io.github.sob1234509876.oc.server.dao.mongo.OcServerMongoBuildingDao;
import io.github.sob1234509876.oc.server.dao.mongo.OcServerMongoCommandDao;
import io.github.sob1234509876.oc.server.dao.mongo.OcServerMongoEntityDao;
import io.github.sob1234509876.oc.server.dao.mongo.OcServerMongoInstructionDao;
import io.github.sob1234509876.oc.server.dao.mongo.OcServerMongoPlayerDao;
import io.github.sob1234509876.oc.server.dao.mongo.OcServerMongoPortalDocDao;
import io.github.sob1234509876.oc.server.dao.mongo.OcServerMongoWorldDao;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.core.MongoTemplate;

@Data
@NoArgsConstructor
@Configuration
public class OcServerMongoConfiguration {

    public static final String DB_NAME = "oc";

    @Bean
    @NonNull
    public MongoTemplate mongoTemplate(@NonNull MongoClient mongoClient) {
        return new MongoTemplate(mongoClient, DB_NAME);
    }

    @Bean
    @NonNull
    public OcServerApiPlayerDao playerDao(@NonNull MongoTemplate mongoTemplate) {
        return new OcServerMongoPlayerDao(mongoTemplate);
    }

    @Bean
    @NonNull
    public OcServerApiWorldDao worldDao(@NonNull MongoTemplate mongoTemplate) {
        return new OcServerMongoWorldDao(mongoTemplate);
    }

    @Bean
    @NonNull
    public OcServerApiEntityDao entityDao(@NonNull MongoTemplate mongoTemplate) {
        return new OcServerMongoEntityDao(mongoTemplate);
    }

    @Bean
    @NonNull
    public OcServerApiBuildingDao buildingDao(@NonNull MongoTemplate mongoTemplate) {
        return new OcServerMongoBuildingDao(mongoTemplate);
    }

    @Bean
    @NonNull
    public OcServerApiPortalDocDao portalDocDao(@NonNull MongoTemplate mongoTemplate) {
        return new OcServerMongoPortalDocDao(mongoTemplate);
    }

    @Bean
    @NonNull
    public OcServerApiCommandDao commandDao(@NonNull MongoTemplate mongoTemplate) {
        return new OcServerMongoCommandDao(mongoTemplate);
    }

    @Bean
    @NonNull
    public OcServerApiInstructionDao instructionDao(@NonNull MongoTemplate mongoTemplate) {
        return new OcServerMongoInstructionDao(mongoTemplate);
    }

}
