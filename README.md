<div align="center">

# 🛡️ RtpTun (Open Source Edition)

**Открытое высокопроизводительное FOSS-решение для защиты сетевого стека, аудита и безопасной передачи данных на Android**

[![Версия](https://img.shields.io/badge/Версия-v1.3.5-blue?style=for-the-badge&logo=android)](../../releases)
[![Лицензия](https://img.shields.io/badge/Лицензия-GNU%20GPL%20v3.0-green?style=for-the-badge&logo=gnu)](LICENSE)
[![Платформа](https://img.shields.io/badge/Android-8.0%20(API%2026)%20--%2016-white?style=for-the-badge&logo=android)](../../releases)
[![Рендеринг](https://img.shields.io/badge/UI-Jetpack%20Compose%20(v1.3.5)-purple?style=for-the-badge&logo=jetpackcompose)](../../#)

</div>

---

> [!WARNING]
> ### ⚠️ ВАЖНОЕ ПРЕДУПРЕЖДЕНИЕ И ПРАВИЛА (DISCLAIMER)
> 1. **Назначение:** Проект **RtpTun** является открытым программным обеспечением (Open Source) под лицензией **GNU GPL v3** и предназначен исключительно для аудита безопасности, защиты приватности персональных данных и передачи трафика в открытых сетях.
> 2. **Правомерность:** Продукт **НЕ СОЗДАВАЛСЯ** и **НЕ ПРЕДНАЗНАЧЕН** для совершения противоправных действий, нарушения авторских прав или несанкционированного доступа.
> 3. **Ответственность:** Авторы оригинальных баз, форков и разработчики **НЕ НЕСУТ** никакой ответственности за сценарии использования ПО конечными пользователями.
> 4. **Условия:** Вся ответственность за соблюдение законодательства своей юрисдикции лежит исключительно на пользователе. Программа поставляется **«КАК ЕСТЬ» (AS IS)** без каких-либо явных или подразумеваемых гарантий.

---

## 🌟 Что нового в версии 1.3.5 (Changelog)

### 🆕 1. Новые режимы работы и гибкий TURN-транспорт
- **Режим VK Teams (`teams`):** Автономная работа **без аккаунта VK, cookies и без указания хешей** — клиент автоматически регистрирует гостя и создаёт собственные звонки (до **54 потоков**, 6 групп по 9 воркеров).
- **Сохранены все классические режимы:**
  - **Анонимный режим (`vkcalls` / `legacy`)** с поддержкой до **6 хешей** (до **162 потоков**).
  - **Cookies VK (`cookies`)** — работа через пул call-only cookies.
- **Гибкий выбор TURN-транспорта в Настройках и Антиблоке:**
  - **TCP** (по умолчанию), **UDP** и **Смешанный (TCP + UDP)** — в смешанном режиме чётные сессии работают через TCP, а нечётные через UDP.

### ⚙️ 2. Стабильность в фоне, пинг и импорт подписок
- **Оптимизация спящего режима:** Добавлен TCP KeepAlive (15s) и `TCP_NODELAY` в ядре `go_client`, а также фильтрация транзитных сетевых обрывов отдельных воркеров при активном туннеле.
- **Исправлен замер пинга (`PingHelper`):** Пинг теперь корректно учитывает выбранный режим (`VK Teams`, `Cookies VK`, `Анонимно`), путь анонимизации и выбранный TURN-транспорт (`TCP` / `UDP` / `Смешанный`).
- **Улучшенный импорт подписок и старт без конфига:**
  - Поддержан импорт профилей с `vkAuthMode: "teams"` и URI-схемы `rtptun://config`, `qwdtt://config`, `wdtt://config`, `ptvb://config`.
  - При попытке запуска без конфигурации приложение открывает пошаговую инструкцию с быстрым переходом во вкладку «Профили».

---

## 💎 О проекте и источниках (Credits & Upstream)

**RtpTun** — это полностью открытый клиент сетевой инкапсуляции и транспортный фреймворк для Android.
* 📄 **Лицензия:** GNU General Public License v3.0 (GPL-3.0)
* 👨‍💻 **Автор оригинальной базы WDTT:** [amurcanov](https://github.com/amurcanov) (`proxy-turn-vk-android`)
* 🚀 **Разработка и форк qWDTT:** [SpaceNeuroX](https://github.com/SpaceNeuroX) (`proxy-turn-vk-android`)

---

## 🛠️ Сборка из исходного кода

### Требования
* **JDK:** OpenJDK 17+
* **Android SDK:** API Level 35+
* **Android NDK:** 26.1+ (проверено на 27.1)
* **Go Compiler:** 1.24+

### Пошаговая сборка

```bash
# 1. Клонирование репозитория
git clone https://github.com/VSd223/RtpTun.git
cd RtpTun

# 2. Сборка нативного Go-ядра (libclient.so для arm64-v8a, armeabi-v7a, x86_64)
cd go_client
# Windows: build_libs.bat
# Затем скопируйте jniLibs/* в app/src/main/jniLibs/
cd ..

# 3. Сборка APK
./gradlew assembleDebug
```

---

## 📋 Формат конфигурации и схемы импорта

### Структура конфигурационной строки
```text
host|port|password|hashes|name|country|workers|expire_unix|vkc|vkAuthMode
```

| Поле | Тип | Описание | Пример |
| :--- | :--- | :--- | :--- |
| `host` | String | IP-адрес или домен узла | `192.0.2.1` |
| `port` | String | Порт сервиса | `56000` |
| `password` | String | Ключ аутентификации | `open_secret_2026` |
| `hashes` | String | Хеши звонков (пусто для `teams`) | `nki-wqEB9x...` |
| `name` | String | Отображаемое имя (с авто-флагом) | `Германия [DE]` |
| `country` | String | ISO-код страны | `DE` |
| `workers` | Int | Количество потоков (9–162 / до 54 для `teams`) | `36` |
| `expire_unix` | Long | Timestamp срока действия | `1787491200` |
| `vkc` | String | Зашифрованный токен cookies (опционально) | `vkc1:...` |
| `vkAuthMode` | String | Режим (`anonymous`, `cookies`, `teams`) | `teams` |

### Поддерживаемые форматы ссылок (URI-схемы):
* `wdtt://<HOST>:<PORT>:0:0:<PASS>:<HASHES>#<NAME>`
* `rtptun://config?name=<NAME>&peer=<HOST>:<PORT>&hashes=<HASHES>&workers=<N>&port=9000&pass=<PASS>&vkAuth=<MODE>`
* `qwdtt://config?name=<NAME>&peer=<HOST>:<PORT>&hashes=<HASHES>&workers=<N>&port=9000&pass=<PASS>`
* `ptvb://config?name=<NAME>&peer=<HOST>:<PORT>&hashes=<HASHES>&workers=<N>&port=9000&pass=<PASS>`

---

## 🔒 Лицензия и условия использования

Проект RtpTun лицензирован в соответствии с GNU General Public License v3.0 (GPLv3):
- Вы можете свободно изучать, изменять и распространять исходный код.
- Любые производные работы обязаны распространяться под аналогичной лицензией GPLv3 с сохранением авторских прав оригинальных создателей.
- Проект придерживается строгой политики отсутствия логов (No-Logs Policy).

*RtpTun Open Source Community · 2026*
