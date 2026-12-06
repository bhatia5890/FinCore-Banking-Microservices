#!/bin/bash
set -e
mysql --protocol=socket -uroot -p"${MYSQL_ROOT_PASSWORD}" <<-EOSQL
  CREATE DATABASE IF NOT EXISTS fincore_auth CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
  CREATE DATABASE IF NOT EXISTS fincore_account CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
  CREATE DATABASE IF NOT EXISTS fincore_payment CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
  CREATE DATABASE IF NOT EXISTS fincore_notification CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
  GRANT ALL PRIVILEGES ON fincore_auth.* TO '${MYSQL_USER}'@'%';
  GRANT ALL PRIVILEGES ON fincore_account.* TO '${MYSQL_USER}'@'%';
  GRANT ALL PRIVILEGES ON fincore_payment.* TO '${MYSQL_USER}'@'%';
  GRANT ALL PRIVILEGES ON fincore_notification.* TO '${MYSQL_USER}'@'%';
  FLUSH PRIVILEGES;
EOSQL
