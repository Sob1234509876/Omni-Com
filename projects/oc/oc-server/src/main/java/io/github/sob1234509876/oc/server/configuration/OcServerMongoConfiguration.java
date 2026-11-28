package io.github.sob1234509876.oc.server.configuration;

import com.mongodb.client.MongoClient;
import io.github.sob1234509876.oc.server.api.command.OcApiCommandDao;
import io.github.sob1234509876.oc.server.api.entity.OcApiBuildingDao;
import io.github.sob1234509876.oc.server.api.entity.OcApiEntityDao;
import io.github.sob1234509876.oc.server.api.instruction.OcApiInstructionDao;
import io.github.sob1234509876.oc.server.api.player.OcApiPlayerDao;
import io.github.sob1234509876.oc.server.api.world.OcApiWorldDao;
import io.github.sob1234509876.oc.server.dao.mongo.OcServerMongoBuildingDao;
import io.github.sob1234509876.oc.server.dao.mongo.OcServerMongoCommandDao;
import io.github.sob1234509876.oc.server.dao.mongo.OcServerMongoEntityDao;
import io.github.sob1234509876.oc.server.dao.mongo.OcServerMongoInstructionDao;
import io.github.sob1234509876.oc.server.dao.mongo.OcServerMongoPlayerDao;
import io.github.sob1234509876.oc.server.dao.mongo.OcServerMongoWorldDao;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.core.MongoTemplate;

@Slf4j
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
    public OcApiPlayerDao playerDao(@NonNull MongoTemplate mongoTemplate) {
        return new OcServerMongoPlayerDao(mongoTemplate);
    }

    @Bean
    @NonNull
    public OcApiWorldDao worldDao(@NonNull MongoTemplate mongoTemplate) {
        return new OcServerMongoWorldDao(mongoTemplate);
    }

    @Bean
    @NonNull
    public OcApiEntityDao entityDao(@NonNull MongoTemplate mongoTemplate) {
        return new OcServerMongoEntityDao(mongoTemplate);
    }

    @Bean
    @NonNull
    public OcApiBuildingDao buildingDao(@NonNull MongoTemplate mongoTemplate) {
        return new OcServerMongoBuildingDao(mongoTemplate);
    }

    @Bean
    @NonNull
    public OcApiCommandDao commandDao(@NonNull MongoTemplate mongoTemplate) {
        return new OcServerMongoCommandDao(mongoTemplate);
    }

    @Bean
    @NonNull
    public OcApiInstructionDao instructionDao(@NonNull MongoTemplate mongoTemplate) {
        return new OcServerMongoInstructionDao(mongoTemplate);
    }

}
