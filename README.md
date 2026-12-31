# MisterX

Основа мода для Minecraft Java Edition 26.4.1 з Fabric. Під час запуску мод записує повідомлення в журнал. Ігрових механік у версії 0.1.0 ще немає.

## Збірка

Встановіть JDK 25 і задайте JAVA_HOME. У корені проєкту виконайте `./gradlew build` (у Windows — `.\gradlew.bat build`). Gradle Wrapper завантажить Gradle 9.9.4 та залежності.

Для встановлення скопіюйте `build/libs/MisterX-0.1.0.jar` у папку `mods` профілю Minecraft 26.4.1 із Fabric Loader 0.20.1 і Fabric API 0.170.1+26.4.1. Файл із суфіксом `-sources` містить вихідний код.

## Розробка

- `./gradlew runClient` запускає клієнт для розробки.
- `./gradlew runServer` запускає тестовий сервер. Сервер потребує прийняття Minecraft EULA.
- `src/main/java` містить спільну точку входу MisterX.
- `src/client/java` містить клієнтську точку входу MisterXClient.
- `src/main/resources/fabric.mod.json` визначає ідентифікатор `misterx`, залежності й точки входу.

Після запуску клієнта перевірте наявність повідомлень `MisterX initialized` і `MisterX client initialized` у `run/logs/latest.log`.
