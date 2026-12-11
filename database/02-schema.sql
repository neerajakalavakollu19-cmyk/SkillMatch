
/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `account_tokens` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `consumed` bit(1) NOT NULL,
  `digest` varchar(255) NOT NULL,
  `expires` datetime(6) DEFAULT NULL,
  `purpose` varchar(255) DEFAULT NULL,
  `version` bigint NOT NULL,
  `owner_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKfa5k19gx82xl0s5p7rkht9mfb` (`digest`),
  KEY `FKrd1rpv6jcsbbhkp4rpl9qkdkh` (`owner_id`),
  CONSTRAINT `FKrd1rpv6jcsbbhkp4rpl9qkdkh` FOREIGN KEY (`owner_id`) REFERENCES `accounts` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `accounts` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created` datetime(6) DEFAULT NULL,
  `email` varchar(255) NOT NULL,
  `enabled` bit(1) NOT NULL,
  `name` varchar(255) NOT NULL,
  `password` varchar(255) NOT NULL,
  `role` enum('ADMIN','CANDIDATE','RECRUITER') NOT NULL,
  `token_version` int NOT NULL,
  `verified` bit(1) NOT NULL,
  `version` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKn7ihswpy07ci568w34q0oi8he` (`email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `application_history` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created` datetime(6) DEFAULT NULL,
  `new_status` varchar(255) DEFAULT NULL,
  `previous_status` varchar(255) DEFAULT NULL,
  `reason` varchar(255) DEFAULT NULL,
  `version` bigint NOT NULL,
  `actor_id` bigint NOT NULL,
  `application_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKfvpkhwba6j58uiqudw6iqfkau` (`actor_id`),
  KEY `FKf01x7pouc4f92bxi0vycnh0w5` (`application_id`),
  CONSTRAINT `FKf01x7pouc4f92bxi0vycnh0w5` FOREIGN KEY (`application_id`) REFERENCES `applications` (`id`),
  CONSTRAINT `FKfvpkhwba6j58uiqudw6iqfkau` FOREIGN KEY (`actor_id`) REFERENCES `accounts` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `applications` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created` datetime(6) DEFAULT NULL,
  `status` varchar(255) NOT NULL,
  `version` bigint NOT NULL,
  `candidate_id` bigint NOT NULL,
  `job_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKkphvsdbcird8yi4ye3ip913d7` (`job_id`,`candidate_id`),
  KEY `IDX964tk816wk6ymciddawrymh0g` (`status`,`created`),
  KEY `FKcwp0txlb8ha92mrw6ia8exx3r` (`candidate_id`),
  CONSTRAINT `FK65weib1lru9dkrbto5pv389vi` FOREIGN KEY (`job_id`) REFERENCES `jobs` (`id`),
  CONSTRAINT `FKcwp0txlb8ha92mrw6ia8exx3r` FOREIGN KEY (`candidate_id`) REFERENCES `accounts` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `audit_logs` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `action` varchar(255) DEFAULT NULL,
  `created` datetime(6) DEFAULT NULL,
  `reason` varchar(255) DEFAULT NULL,
  `subject_id` bigint DEFAULT NULL,
  `subject_type` varchar(255) DEFAULT NULL,
  `version` bigint NOT NULL,
  `actor_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `IDX1nl6b6ks2d8pi0vaafae3tvmr` (`created`),
  KEY `FKdwt5xfj7l4bqgvba7uhiospl2` (`actor_id`),
  CONSTRAINT `FKdwt5xfj7l4bqgvba7uhiospl2` FOREIGN KEY (`actor_id`) REFERENCES `accounts` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `companies` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `details` longtext,
  `name` varchar(255) NOT NULL,
  `reason` varchar(255) DEFAULT NULL,
  `reviewed` datetime(6) DEFAULT NULL,
  `status` varchar(255) NOT NULL,
  `version` bigint NOT NULL,
  `owner_id` bigint NOT NULL,
  `reviewer_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKqcu79liq208fkmy3fjmeby8wd` (`owner_id`),
  KEY `FK99ffo0rclrvexw8f3gx997wvl` (`reviewer_id`),
  CONSTRAINT `FK99ffo0rclrvexw8f3gx997wvl` FOREIGN KEY (`reviewer_id`) REFERENCES `accounts` (`id`),
  CONSTRAINT `FKqcu79liq208fkmy3fjmeby8wd` FOREIGN KEY (`owner_id`) REFERENCES `accounts` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `content_reports` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created` datetime(6) DEFAULT NULL,
  `reason` varchar(255) DEFAULT NULL,
  `resolution` varchar(255) DEFAULT NULL,
  `status` varchar(255) DEFAULT NULL,
  `version` bigint NOT NULL,
  `job_id` bigint NOT NULL,
  `owner_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKqf75c15s4tk9nn7xb4wwim8wr` (`job_id`),
  KEY `FK1rlm0cx1k81kcvoihx7t3yjru` (`owner_id`),
  CONSTRAINT `FK1rlm0cx1k81kcvoihx7t3yjru` FOREIGN KEY (`owner_id`) REFERENCES `accounts` (`id`),
  CONSTRAINT `FKqf75c15s4tk9nn7xb4wwim8wr` FOREIGN KEY (`job_id`) REFERENCES `jobs` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `interviews` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created` datetime(6) DEFAULT NULL,
  `feedback` longtext,
  `instructions` longtext,
  `mode` varchar(255) DEFAULT NULL,
  `reason` varchar(255) DEFAULT NULL,
  `reminded` bit(1) NOT NULL,
  `starts` datetime(6) DEFAULT NULL,
  `status` varchar(255) DEFAULT NULL,
  `venue` varchar(255) DEFAULT NULL,
  `version` bigint NOT NULL,
  `zone` varchar(255) DEFAULT NULL,
  `application_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKok2bail5ls3jjbjgl5c6nt620` (`application_id`),
  CONSTRAINT `FKok2bail5ls3jjbjgl5c6nt620` FOREIGN KEY (`application_id`) REFERENCES `applications` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `jobs` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created` datetime(6) DEFAULT NULL,
  `deadline` date NOT NULL,
  `details` longtext,
  `employment` varchar(255) NOT NULL,
  `experience_max` int NOT NULL,
  `experience_min` int NOT NULL,
  `location` varchar(255) NOT NULL,
  `reason` varchar(255) DEFAULT NULL,
  `salary_max` int NOT NULL,
  `salary_min` int NOT NULL,
  `skill_search` varchar(2200) DEFAULT NULL,
  `status` varchar(255) NOT NULL,
  `title` varchar(255) NOT NULL,
  `updated` datetime(6) DEFAULT NULL,
  `vacancies` int NOT NULL,
  `version` bigint NOT NULL,
  `company_id` bigint NOT NULL,
  `owner_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `IDX156j37vxim3vg65nhbghejnar` (`status`,`deadline`),
  KEY `IDXrewou7lxwq4y55rniw2okd3mi` (`title`),
  KEY `FKrtmqcrktb6s7xq8djbs2a2war` (`company_id`),
  KEY `FK4tj2o5d80v1jhi8uxgwv1bb3h` (`owner_id`),
  CONSTRAINT `FK4tj2o5d80v1jhi8uxgwv1bb3h` FOREIGN KEY (`owner_id`) REFERENCES `accounts` (`id`),
  CONSTRAINT `FKrtmqcrktb6s7xq8djbs2a2war` FOREIGN KEY (`company_id`) REFERENCES `companies` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `notifications` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created` datetime(6) DEFAULT NULL,
  `message` varchar(255) DEFAULT NULL,
  `seen` bit(1) NOT NULL,
  `version` bigint NOT NULL,
  `owner_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKag5ith9ak9afsl4x3n8kvx6hk` (`owner_id`),
  CONSTRAINT `FKag5ith9ak9afsl4x3n8kvx6hk` FOREIGN KEY (`owner_id`) REFERENCES `accounts` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `profiles` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `active` bit(1) NOT NULL,
  `deactivated` bit(1) NOT NULL,
  `details` longtext,
  `resume_id` bigint DEFAULT NULL,
  `version` bigint NOT NULL,
  `owner_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKtakn7bk2nbw9h32vgfe4b7w8w` (`owner_id`),
  CONSTRAINT `FKmb8sau1312thioda5qv5pb94r` FOREIGN KEY (`owner_id`) REFERENCES `accounts` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `saved_jobs` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `version` bigint NOT NULL,
  `job_id` bigint NOT NULL,
  `owner_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK6irdgdom63efljvrcoppbi6iu` (`owner_id`,`job_id`),
  KEY `FKawvc9t3d3efu6ta6h30tb984t` (`job_id`),
  CONSTRAINT `FKawvc9t3d3efu6ta6h30tb984t` FOREIGN KEY (`job_id`) REFERENCES `jobs` (`id`),
  CONSTRAINT `FKod8yyww71j7us14nxnj5qvipm` FOREIGN KEY (`owner_id`) REFERENCES `accounts` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `stored_files` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `content_type` varchar(255) DEFAULT NULL,
  `created` datetime(6) DEFAULT NULL,
  `original_name` varchar(255) DEFAULT NULL,
  `purpose` varchar(255) DEFAULT NULL,
  `size` bigint NOT NULL,
  `storage_key` varchar(255) DEFAULT NULL,
  `subject` bigint DEFAULT NULL,
  `version` bigint NOT NULL,
  `owner_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKa1pq9xc8cbwjcjvqgw32ucks2` (`owner_id`),
  CONSTRAINT `FKa1pq9xc8cbwjcjvqgw32ucks2` FOREIGN KEY (`owner_id`) REFERENCES `accounts` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

