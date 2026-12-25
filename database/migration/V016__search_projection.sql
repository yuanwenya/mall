CREATE TABLE pms_brand(id BIGINT UNSIGNED PRIMARY KEY,name VARCHAR(100) NOT NULL) ENGINE=InnoDB;
INSERT INTO pms_brand VALUES(1,'学习品牌');
ALTER TABLE pms_product ADD COLUMN brand_id BIGINT UNSIGNED NULL,
 ADD CONSTRAINT fk_product_brand FOREIGN KEY(brand_id) REFERENCES pms_brand(id);
ALTER TABLE pms_product ADD CONSTRAINT ck_product_search_version CHECK(version<9223372036854775807);
CREATE TABLE search_write_gate(id INT PRIMARY KEY,mode VARCHAR(16) NOT NULL,owner VARCHAR(64) NULL,
 CHECK(mode IN ('OPEN','MAINTENANCE'))) ENGINE=InnoDB;
INSERT INTO search_write_gate VALUES(1,'OPEN',NULL);
CREATE TABLE search_projection_task(product_id BIGINT UNSIGNED PRIMARY KEY,requested_version BIGINT NOT NULL,
 applied_version BIGINT NOT NULL DEFAULT -1,state VARCHAR(16) NOT NULL DEFAULT 'NEW',attempts INT NOT NULL DEFAULT 0,
 next_attempt_at DATETIME(3) NOT NULL,lease_until DATETIME(3) NULL,token VARCHAR(64) NULL,last_error VARCHAR(200) NULL,
 CHECK(state IN ('NEW','PROCESSING','RETRY','DONE','DEAD')),KEY idx_search_due(state,next_attempt_at,product_id)) ENGINE=InnoDB;
CREATE TABLE search_inbox(event_id VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
 product_id BIGINT UNSIGNED NOT NULL,product_version BIGINT NOT NULL,payload_hash CHAR(64) NOT NULL,received_at DATETIME(3) NOT NULL) ENGINE=InnoDB;
CREATE TABLE search_message_failure(failure_key CHAR(64) PRIMARY KEY,raw_body MEDIUMBLOB NOT NULL,reason VARCHAR(64) NOT NULL,created_at DATETIME(3) NOT NULL) ENGINE=InnoDB;
INSERT INTO outbox_event(event_id,producer,aggregate_type,aggregate_id,aggregate_version,event_type,payload,state,attempts,next_attempt_at,created_at,updated_at)
 SELECT REPLACE(UUID(),'-',''),'mall-admin','PRODUCT',id,version,'PRODUCT_CHANGED',JSON_OBJECT('schemaVersion',1,'productId',id,'version',version),'NEW',0,UTC_TIMESTAMP(3),UTC_TIMESTAMP(3),UTC_TIMESTAMP(3) FROM pms_product;

