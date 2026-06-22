# Android Pad Native Client Implementation Plan

> **For agentic workers:** REQUIRED SUB-LEVEL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a native Android Pad client that can import existing review data (`items.json`, `progress.json`) and provide the same review workflow as the current web client: daily session queue, rating-driven scheduling, TTS playback, and sentence context with page images.

**Architecture:** Kotlin + Jetpack Compose single-activity app using MVVM + Repository pattern. Domain logic (scheduler, rating, models) is pure Kotlin and unit-tested. Data layer reads/writes the existing JSON files for backward compatibility plus a lightweight DataStore for app settings. Services wrap Android-specific capabilities (`TextToSpeech`, `PdfRenderer`). UI is split into a review screen, a bank/search screen, and a settings/import screen.

**Tech Stack:** Kotlin, Jetpack Compose, Navigation Compose, ViewModel, Kotlinx Serialization, Hilt (optional but recommended), `android.speech.tts.TextToSpeech`, `android.graphics.pdf.PdfRenderer`, Coil, JUnit, Turbine (for Flow testing).

---

## File Structure

```text
android/
├── app/
│   ├── build.gradle.kts
│   └── src/main/java/com/example/wordreview/
│       ├── MainActivity.kt
│       ├── WordReviewApplication.kt
│       ├── data/
│       │   ├── local/
│       │   │   ├── JsonDataSource.kt          # Read/write items.json / progress.json
│       │   │   └── SettingsDataStore.kt       # speechRate, import path, etc.
│       │   ├── model/
│       │   │   ├── ItemDto.kt                 # Kotlin copy of existing item schema
│       │   │   └── ProgressDto.kt             # Kotlin copy of existing progress schema
│       │   └── repository/
│       │       ├── ItemRepository.kt
│       │       └── ProgressRepository.kt
│       ├── domain/
│       │   ├── model/
│       │   │   ├── ReviewItem.kt              # Domain model used by UI
│       │   │   ├── ReviewProgress.kt
│       │   │   └── Rating.kt                  # AGAIN, HARD, GOOD, EASY
│       │   └── scheduler/
│       │       └── ReviewScheduler.kt         # Ebbinghaus intervals + due date logic
│       ├── service/
│       │   ├── TtsService.kt                  # TextToSpeech wrapper
│       │   └── PdfRenderService.kt            # PdfRenderer wrapper + bitmap cache
│       └── ui/
│           ├── AppNavHost.kt                  # Navigation Compose host
│           ├── review/
│           │   ├── ReviewScreen.kt
│           │   └── ReviewViewModel.kt
│           ├── bank/
│           │   ├── BankScreen.kt
│           │   └── BankViewModel.kt
│           ├── settings/
│           │   ├── SettingsScreen.kt
│           │   └── SettingsViewModel.kt
│           └── components/
│               ├── AudioControls.kt           # word/sentence + rate slider
│               ├── SentenceCard.kt
│               └── RatingBar.kt
```

**Existing files to keep untouched:** `review_system/app.py`, `review_system/importer.py`, web static files. The Android app lives in a new `android/` directory and consumes the same JSON data files.

---

## Phase 1: Bootstrap the Android Module

### Task 1: Create the `android/` directory and base Gradle files

**Files:**
- Create: `android/settings.gradle.kts`
- Create: `android/build.gradle.kts`
- Create: `android/gradle.properties`
- Create: `android/app/build.gradle.kts`

- [ ] **Step 1: Create root Gradle files**

`android/settings.gradle.kts`:
```kotlin
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "WordReview"
include(":app")
```

`android/build.gradle.kts`:
```kotlin
plugins {
    id("com.android.application") version "8.2.2" apply false
    id("org.jetbrains.kotlin.android") version "1.9.22" apply false
    id("com.google.dagger.hilt.android") version "2.50" apply false
    id("org.jetbrains.kotlin.kapt") version "1.9.22" apply false
}
```

`android/gradle.properties`:
```properties
org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
android.useAndroidX=true
kotlin.code.style=official
android.nonTransitiveRClass=true
```

- [ ] **Step 2: Create app module build file**

`android/app/build.gradle.kts`:
```kotlin
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.dagger.hilt.android")
    id("org.jetbrains.kotlin.kapt")
}

android {
    namespace = "com.example.wordreview"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.wordreview"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.8"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation(platform("androidx.compose:compose-bom:2024.02.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.navigation:navigation-compose:2.7.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
    implementation("androidx.datastore:datastore-preferences:1.0.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.2")
    implementation("io.coil-kt:coil-compose:2.5.0")
    implementation("com.google.dagger:hilt-android:2.50")
    kapt("com.google.dagger:hilt-compiler:2.50")
    implementation("androidx.hilt:hilt-navigation-compose:1.1.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("app.cash.turbine:turbine:1.0.0")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.7.3")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
}
```

- [ ] **Step 3: Commit**

```bash
git add android/
git commit -m "chore(android): bootstrap Android module with Compose"
```

---

### Task 2: Add application manifest and entry point

**Files:**
- Create: `android/app/src/main/AndroidManifest.xml`
- Create: `android/app/src/main/java/com/example/wordreview/WordReviewApplication.kt`
- Create: `android/app/src/main/java/com/example/wordreview/MainActivity.kt`

- [ ] **Step 1: Create manifest**

`android/app/src/main/AndroidManifest.xml`:
```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:tools="http://schemas.android.com/tools">

    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.READ_EXTERNAL_STORAGE"
        android:maxSdkVersion="32" />

    <application
        android:name=".WordReviewApplication"
        android:allowBackup="true"
        android:icon="@mipmap/ic_launcher"
        android:label="@string/app_name"
        android:roundIcon="@mipmap/ic_launcher_round"
        android:supportsRtl="true"
        android:theme="@style/Theme.WordReview"
        tools:targetApi="34">
        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:theme="@style/Theme.WordReview">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
```

- [ ] **Step 2: Create application class**

`android/app/src/main/java/com/example/wordreview/WordReviewApplication.kt`:
```kotlin
package com.example.wordreview

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class WordReviewApplication : Application()
```

- [ ] **Step 3: Create main activity**

`android/app/src/main/java/com/example/wordreview/MainActivity.kt`:
```kotlin
package com.example.wordreview

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.example.wordreview.ui.AppNavHost
import com.example.wordreview.ui.theme.WordReviewTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            WordReviewTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavHost()
                }
            }
        }
    }
}
```

- [ ] **Step 4: Add required string/theme resources**

`android/app/src/main/res/values/strings.xml`:
```xml
<resources>
    <string name="app_name">Word Review</string>
</resources>
```

`android/app/src/main/res/values/themes.xml`:
```xml
<resources>
    <style name="Theme.WordReview" parent="android:Theme.Material.Light.NoActionBar" />
</resources>
```

- [ ] **Step 5: Commit**

```bash
git add android/app/src/main
git commit -m "feat(android): add manifest, application and main activity"
```


## Phase 2: Data Models and JSON Compatibility

### Task 3: Define DTOs matching existing JSON schema

**Files:**
- Create: `android/app/src/main/java/com/example/wordreview/data/model/ItemDto.kt`
- Create: `android/app/src/main/java/com/example/wordreview/data/model/ProgressDto.kt`
- Create: `android/app/src/test/java/com/example/wordreview/data/model/ItemDtoTest.kt`

- [ ] **Step 1: Write the failing test**

`android/app/src/test/java/com/example/wordreview/data/model/ItemDtoTest.kt`:
```kotlin
package com.example.wordreview.data.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class ItemDtoTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun parsesMinimalItem() {
        val raw = """
            {
              "id": "abc123",
              "no": 1,
              "word": "rainbow",
              "normalized_word": "rainbow",
              "question": "What is a rainbow?",
              "story_answer": "彩虹",
              "scene_hint": "A rainbow!",
              "episode": "p2 The Rainbow",
              "speaker": "Peppa",
              "page": 3,
              "sentence": "A rainbow!",
              "script_pdf": "p2(full permission).pdf",
              "image_path": "data/page_images/abc.png",
              "source_vocab_pdf": "vocab_auto_generated.pdf",
              "needs_review": false,
              "confidence": 0,
              "manual": false,
              "user_edited": false
            }
        """.trimIndent()
        val item = json.decodeFromString(ItemDto.serializer(), raw)
        assertEquals("rainbow", item.word)
        assertEquals(1, item.no)
        assertEquals("Peppa", item.speaker)
    }
}
```

Run:
```bash
cd android && ./gradlew :app:testDebugUnitTest --tests "com.example.wordreview.data.model.ItemDtoTest"
```
Expected: FAIL - `ItemDto` not found.

- [ ] **Step 2: Create ItemDto**

`android/app/src/main/java/com/example/wordreview/data/model/ItemDto.kt`:
```kotlin
package com.example.wordreview.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ItemDto(
    val id: String,
    val no: Int,
    val word: String,
    @SerialName("normalized_word") val normalizedWord: String? = null,
    val question: String? = null,
    @SerialName("story_answer") val storyAnswer: String? = null,
    @SerialName("scene_hint") val sceneHint: String? = null,
    val episode: String? = null,
    val speaker: String? = null,
    val page: Int? = null,
    val sentence: String? = null,
    @SerialName("script_pdf") val scriptPdf: String? = null,
    @SerialName("image_path") val imagePath: String? = null,
    @SerialName("source_vocab_pdf") val sourceVocabPdf: String? = null,
    @SerialName("source_vocab_pdfs") val sourceVocabPdfs: List<String> = emptyList(),
    @SerialName("original_fragment") val originalFragment: String? = null,
    @SerialName("original_fragments") val originalFragments: List<String> = emptyList(),
    val contexts: List<ContextDto> = emptyList(),
    val guide: List<String>? = null,
    @SerialName("needs_review") val needsReview: Boolean = false,
    val confidence: Int = 0,
    val manual: Boolean = false,
    @SerialName("user_edited") val userEdited: Boolean = false
)

@Serializable
data class ContextDto(
    val episode: String? = null,
    @SerialName("book_no") val bookNo: Int? = null,
    val speaker: String? = null,
    val page: Int? = null,
    val sentence: String? = null,
    @SerialName("script_pdf") val scriptPdf: String? = null,
    @SerialName("script_pdf_path") val scriptPdfPath: String? = null,
    @SerialName("context_lines") val contextLines: List<ContextLineDto> = emptyList()
)

@Serializable
data class ContextLineDto(
    val speaker: String? = null,
    val text: String? = null
)
```

- [ ] **Step 3: Create ProgressDto**

`android/app/src/main/java/com/example/wordreview/data/model/ProgressDto.kt`:
```kotlin
package com.example.wordreview.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ProgressDto(
    val version: Int = 1,
    val items: Map<String, ItemProgressDto> = emptyMap()
)

@Serializable
data class ItemProgressDto(
    val box: Int = 0,
    val step: Int = 0,
    val streak: Int = 0,
    val due: String? = null,
    @SerialName("last_review") val lastReview: String? = null,
    @SerialName("last_rating") val lastRating: String? = null,
    val reviews: List<ReviewRecordDto> = emptyList()
)

@Serializable
data class ReviewRecordDto(
    val date: String,
    val rating: String
)
```

- [ ] **Step 4: Run tests**

Run:
```bash
cd android && ./gradlew :app:testDebugUnitTest --tests "com.example.wordreview.data.model.ItemDtoTest"
```
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add android/app/src/main/java/com/example/wordreview/data/model android/app/src/test
git commit -m "feat(android): add Kotlin DTOs for items and progress JSON"
```

---

### Task 4: Define domain models

**Files:**
- Create: `android/app/src/main/java/com/example/wordreview/domain/model/Rating.kt`
- Create: `android/app/src/main/java/com/example/wordreview/domain/model/ReviewItem.kt`
- Create: `android/app/src/main/java/com/example/wordreview/domain/model/ReviewProgress.kt`

- [ ] **Step 1: Create Rating enum**

`android/app/src/main/java/com/example/wordreview/domain/model/Rating.kt`:
```kotlin
package com.example.wordreview.domain.model

enum class Rating {
    AGAIN, HARD, GOOD, EASY;

    companion object {
        fun fromString(value: String): Rating =
            entries.find { it.name.equals(value, ignoreCase = true) }
                ?: GOOD
    }
}
```

- [ ] **Step 2: Create ReviewItem**

`android/app/src/main/java/com/example/wordreview/domain/model/ReviewItem.kt`:
```kotlin
package com.example.wordreview.domain.model

data class ReviewItem(
    val id: String,
    val no: Int,
    val word: String,
    val normalizedWord: String,
    val question: String,
    val storyAnswer: String,
    val sceneHint: String,
    val episode: String,
    val speaker: String,
    val page: Int,
    val sentence: String,
    val scriptPdf: String,
    val imagePath: String?,
    val sourceVocabPdf: String?,
    val needsReview: Boolean,
    val confidence: Int,
    val manual: Boolean,
    val userEdited: Boolean
)
```

- [ ] **Step 3: Add ItemsFileDto wrapper**

`android/app/src/main/java/com/example/wordreview/data/model/ItemsFileDto.kt`:
```kotlin
package com.example.wordreview.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ItemsFileDto(
    val version: Int = 1,
    @SerialName("generated_at") val generatedAt: String = "",
    val stats: Map<String, String> = emptyMap(),
    val items: List<ItemDto> = emptyList()
)
```

- [ ] **Step 4: Create ReviewProgress**

`android/app/src/main/java/com/example/wordreview/domain/model/ReviewProgress.kt`:
```kotlin
package com.example.wordreview.domain.model

import java.time.LocalDate

data class ReviewProgress(
    val itemId: String,
    val box: Int,
    val step: Int,
    val streak: Int,
    val due: LocalDate,
    val lastReview: LocalDate?,
    val lastRating: Rating?,
    val reviews: List<ReviewRecord>
)

data class ReviewRecord(
    val date: LocalDate,
    val rating: Rating
)
```

- [ ] **Step 5: Commit**

```bash
git add android/app/src/main/java/com/example/wordreview/data/model android/app/src/main/java/com/example/wordreview/domain/model android/app/src/test

git commit -m "feat(android): add DTOs and domain models for review data"
```

---

## Phase 3: Data Persistence and Repository

### Task 5: Implement JSON data source

**Files:**
- Create: `android/app/src/main/java/com/example/wordreview/data/local/JsonDataSource.kt`
- Create: `android/app/src/test/java/com/example/wordreview/data/local/JsonDataSourceTest.kt`

- [ ] **Step 1: Write the failing test**

`android/app/src/test/java/com/example/wordreview/data/local/JsonDataSourceTest.kt`:
```kotlin
package com.example.wordreview.data.local

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.wordreview.data.model.ItemDto
import com.example.wordreview.data.model.ItemsFileDto
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class JsonDataSourceTest {
    private lateinit var context: Context
    private lateinit var dataDir: File

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        dataDir = File(context.filesDir, "data").apply { mkdirs() }
    }

    @Test
    fun readsItemsFromFile() = runTest {
        File(dataDir, "items.json").writeText(
            """
            {
              "version": 1,
              "generated_at": "2026-06-21T14:07:42",
              "stats": {},
              "items": [
                {"id": "a", "no": 1, "word": "rainbow", "needs_review": false, "confidence": 0, "manual": false, "user_edited": false}
              ]
            }
            """.trimIndent()
        )
        val dataSource = JsonDataSource(context)
        val items = dataSource.loadItems()
        assertEquals(1, items.size)
        assertEquals("rainbow", items.first().word)
    }
}
```

Run:
```bash
cd android && ./gradlew :app:testDebugUnitTest --tests "com.example.wordreview.data.local.JsonDataSourceTest"
```
Expected: FAIL - missing class.

- [ ] **Step 2: Add Robolectric dependency**

Add to `android/app/build.gradle.kts` in `dependencies` block:
```kotlin
testImplementation("org.robolectric:robolectric:4.11.1")
```

- [ ] **Step 3: Create the data source**

`android/app/src/main/java/com/example/wordreview/data/local/JsonDataSource.kt`:
```kotlin
package com.example.wordreview.data.local

import android.content.Context
import com.example.wordreview.data.model.ItemDto
import com.example.wordreview.data.model.ItemsFileDto
import com.example.wordreview.data.model.ProgressDto
import kotlinx.serialization.json.Json
import java.io.File

class JsonDataSource(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
    }

    private val dataDir: File
        get() = File(context.filesDir, "data").apply { mkdirs() }

    private val itemsFile: File
        get() = File(dataDir, "items.json")

    private val progressFile: File
        get() = File(dataDir, "progress.json")

    fun loadItems(): List<ItemDto> {
        if (!itemsFile.exists()) return emptyList()
        val text = itemsFile.readText()
        return json.decodeFromString(ItemsFileDto.serializer(), text).items
    }

    fun saveItems(items: List<ItemDto>) {
        val fileDto = ItemsFileDto(
            version = 1,
            generatedAt = "",
            stats = emptyMap(),
            items = items
        )
        itemsFile.writeText(json.encodeToString(ItemsFileDto.serializer(), fileDto))
    }

    fun loadProgress(): ProgressDto {
        if (!progressFile.exists()) return ProgressDto()
        return json.decodeFromString(ProgressDto.serializer(), progressFile.readText())
    }

    fun saveProgress(progress: ProgressDto) {
        progressFile.writeText(json.encodeToString(ProgressDto.serializer(), progress))
    }
}
```

- [ ] **Step 4: Run tests**

Run:
```bash
cd android && ./gradlew :app:testDebugUnitTest --tests "com.example.wordreview.data.local.JsonDataSourceTest"
```
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add android/app/build.gradle.kts android/app/src/main/java/com/example/wordreview/data/local android/app/src/test
git commit -m "feat(android): add JSON data source for items and progress"
```


### Task 6: Implement repositories and DTO-to-domain mapping

**Files:**
- Create: `android/app/src/main/java/com/example/wordreview/data/repository/ItemRepository.kt`
- Create: `android/app/src/main/java/com/example/wordreview/data/repository/ProgressRepository.kt`
- Create: `android/app/src/main/java/com/example/wordreview/data/repository/Mapper.kt`

- [ ] **Step 1: Create mapper functions**

`android/app/src/main/java/com/example/wordreview/data/repository/Mapper.kt`:
```kotlin
package com.example.wordreview.data.repository

import com.example.wordreview.data.model.ItemDto
import com.example.wordreview.data.model.ItemProgressDto
import com.example.wordreview.data.model.ProgressDto
import com.example.wordreview.domain.model.Rating
import com.example.wordreview.domain.model.ReviewItem
import com.example.wordreview.domain.model.ReviewProgress
import com.example.wordreview.domain.model.ReviewRecord
import java.time.LocalDate

fun ItemDto.toDomain(): ReviewItem = ReviewItem(
    id = id,
    no = no,
    word = word,
    normalizedWord = normalizedWord ?: word.lowercase(),
    question = question ?: "",
    storyAnswer = storyAnswer ?: "",
    sceneHint = sceneHint ?: "",
    episode = episode ?: "",
    speaker = speaker ?: "",
    page = page ?: 0,
    sentence = sentence ?: "",
    scriptPdf = scriptPdf ?: "",
    imagePath = imagePath,
    sourceVocabPdf = sourceVocabPdf,
    needsReview = needsReview,
    confidence = confidence,
    manual = manual,
    userEdited = userEdited
)

fun ReviewItem.toDto(): ItemDto = ItemDto(
    id = id,
    no = no,
    word = word,
    normalizedWord = normalizedWord,
    question = question,
    storyAnswer = storyAnswer,
    sceneHint = sceneHint,
    episode = episode,
    speaker = speaker,
    page = page,
    sentence = sentence,
    scriptPdf = scriptPdf,
    imagePath = imagePath,
    sourceVocabPdf = sourceVocabPdf,
    needsReview = needsReview,
    confidence = confidence,
    manual = manual,
    userEdited = userEdited
)

fun ProgressDto.toDomain(): Map<String, ReviewProgress> =
    items.mapValues { (_, dto) ->
        ReviewProgress(
            itemId = dto.key,
            box = dto.value.box,
            step = dto.value.step,
            streak = dto.value.streak,
            due = dto.value.due?.let { LocalDate.parse(it) } ?: LocalDate.now(),
            lastReview = dto.value.lastReview?.let { LocalDate.parse(it) },
            lastRating = dto.value.lastRating?.let { Rating.fromString(it) },
            reviews = dto.value.reviews.map { r ->
                ReviewRecord(
                    date = LocalDate.parse(r.date),
                    rating = Rating.fromString(r.rating)
                )
            }
        )
    }

fun Map<String, ReviewProgress>.toDto(): ProgressDto = ProgressDto(
    version = 1,
    items = mapValues { (_, progress) ->
        ItemProgressDto(
            box = progress.box,
            step = progress.step,
            streak = progress.streak,
            due = progress.due.toString(),
            lastReview = progress.lastReview?.toString(),
            lastRating = progress.lastRating?.name?.lowercase(),
            reviews = progress.reviews.map { r ->
                com.example.wordreview.data.model.ReviewRecordDto(
                    date = r.date.toString(),
                    rating = r.rating.name.lowercase()
                )
            }
        )
    }
)
```

- [ ] **Step 2: Create ItemRepository**

`android/app/src/main/java/com/example/wordreview/data/repository/ItemRepository.kt`:
```kotlin
package com.example.wordreview.data.repository

import com.example.wordreview.data.local.JsonDataSource
import com.example.wordreview.domain.model.ReviewItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ItemRepository(private val dataSource: JsonDataSource) {
    suspend fun loadItems(): List<ReviewItem> = withContext(Dispatchers.IO) {
        dataSource.loadItems().map { it.toDomain() }
    }

    suspend fun saveItems(items: List<ReviewItem>) = withContext(Dispatchers.IO) {
        dataSource.saveItems(items.map { it.toDto() })
    }
}
```

- [ ] **Step 3: Create ProgressRepository**

`android/app/src/main/java/com/example/wordreview/data/repository/ProgressRepository.kt`:
```kotlin
package com.example.wordreview.data.repository

import com.example.wordreview.data.local.JsonDataSource
import com.example.wordreview.domain.model.ReviewProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ProgressRepository(private val dataSource: JsonDataSource) {
    suspend fun loadProgress(): Map<String, ReviewProgress> = withContext(Dispatchers.IO) {
        dataSource.loadProgress().toDomain()
    }

    suspend fun saveProgress(progress: Map<String, ReviewProgress>) = withContext(Dispatchers.IO) {
        dataSource.saveProgress(progress.toDto())
    }
}
```

- [ ] **Step 4: Commit**

```bash
git add android/app/src/main/java/com/example/wordreview/data/repository
git commit -m "feat(android): add repository layer with DTO-domain mapping"
```

---

## Phase 4: Review Scheduling Domain Logic

### Task 7: Implement ReviewScheduler

**Files:**
- Create: `android/app/src/main/java/com/example/wordreview/domain/scheduler/ReviewScheduler.kt`
- Create: `android/app/src/test/java/com/example/wordreview/domain/scheduler/ReviewSchedulerTest.kt`

- [ ] **Step 1: Write the failing test**

`android/app/src/test/java/com/example/wordreview/domain/scheduler/ReviewSchedulerTest.kt`:
```kotlin
package com.example.wordreview.domain.scheduler

import com.example.wordreview.domain.model.Rating
import com.example.wordreview.domain.model.ReviewProgress
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ReviewSchedulerTest {
    private val scheduler = ReviewScheduler()
    private val today = LocalDate.of(2026, 6, 21)

    @Test
    fun goodMovesToNextInterval() {
        val progress = ReviewProgress(
            itemId = "a",
            box = 0,
            step = 0,
            streak = 0,
            due = today,
            lastReview = null,
            lastRating = null,
            reviews = emptyList()
        )
        val updated = scheduler.applyRating(progress, Rating.GOOD, today)
        assertEquals(1, updated.step)
        assertEquals(today.plusDays(1), updated.due)
    }

    @Test
    fun easySkipsOneStep() {
        val progress = ReviewProgress(
            itemId = "a", box = 0, step = 0, streak = 0,
            due = today, lastReview = null, lastRating = null, reviews = emptyList()
        )
        val updated = scheduler.applyRating(progress, Rating.EASY, today)
        assertEquals(2, updated.step)
        assertEquals(today.plusDays(4), updated.due)
    }
}
```

Run:
```bash
cd android && ./gradlew :app:testDebugUnitTest --tests "com.example.wordreview.domain.scheduler.ReviewSchedulerTest"
```
Expected: FAIL - class not found.

- [ ] **Step 2: Implement scheduler**

`android/app/src/main/java/com/example/wordreview/domain/scheduler/ReviewScheduler.kt`:
```kotlin
package com.example.wordreview.domain.scheduler

import com.example.wordreview.domain.model.Rating
import com.example.wordreview.domain.model.ReviewItem
import com.example.wordreview.domain.model.ReviewProgress
import com.example.wordreview.domain.model.ReviewRecord
import java.time.LocalDate

class ReviewScheduler {
    private val intervals = listOf(1, 2, 4, 7, 15, 30, 60, 90)

    fun applyRating(progress: ReviewProgress, rating: Rating, today: LocalDate): ReviewProgress {
        val nextStep = when (rating) {
            Rating.AGAIN -> 0
            Rating.HARD -> 0
            Rating.GOOD -> (progress.step + 1).coerceAtMost(intervals.size - 1)
            Rating.EASY -> (progress.step + 2).coerceAtMost(intervals.size - 1)
        }
        val days = when (rating) {
            Rating.AGAIN -> 1
            Rating.HARD -> 1
            Rating.GOOD -> intervals.getOrElse(nextStep) { 1 }
            Rating.EASY -> intervals.getOrElse(nextStep) { 1 }
        }
        return progress.copy(
            step = nextStep,
            streak = if (rating == Rating.AGAIN) 0 else progress.streak + 1,
            due = today.plusDays(days.toLong()),
            lastReview = today,
            lastRating = rating,
            reviews = progress.reviews + ReviewRecord(today, rating)
        )
    }

    fun dueItems(
        items: List<ReviewItem>,
        progressMap: Map<String, ReviewProgress>,
        today: LocalDate,
        limit: Int = 12
    ): List<ReviewItem> {
        return items
            .filter { (progressMap[it.id]?.due ?: today) <= today }
            .sortedBy { progressMap[it.id]?.due ?: today }
            .take(limit)
    }
}
```

- [ ] **Step 3: Run tests**

Run:
```bash
cd android && ./gradlew :app:testDebugUnitTest --tests "com.example.wordreview.domain.scheduler.ReviewSchedulerTest"
```
Expected: PASS.

- [ ] **Step 4: Commit**

```bash
git add android/app/src/main/java/com/example/wordreview/domain/scheduler android/app/src/test
git commit -m "feat(android): add Ebbinghaus review scheduler"
```


## Phase 5: Android Platform Services

### Task 8: Implement TTS service

**Files:**
- Create: `android/app/src/main/java/com/example/wordreview/service/TtsService.kt`

- [ ] **Step 1: Create TTS service wrapper**

`android/app/src/main/java/com/example/wordreview/service/TtsService.kt`:
```kotlin
package com.example.wordreview.service

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

class TtsService(context: Context) {
    private var tts: TextToSpeech? = null
    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready

    init {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                selectEnglishVoice()
                _ready.value = true
            }
        }
    }

    private fun selectEnglishVoice() {
        val engine = tts ?: return
        engine.language = Locale.US
        val voices = engine.voices ?: return
        val englishVoices = voices.filter { it.locale.language.equals("en", ignoreCase = true) }
        val preferred = englishVoices.firstOrNull {
            Regex("samantha|victoria|alex|allison|kate|jenny|aria|guy|natural|premium|enhanced|neural", RegexOption.IGNORE_CASE)
                .containsMatchIn(it.name)
        } ?: englishVoices.firstOrNull { it.locale == Locale.US }
        ?: englishVoices.firstOrNull()
        preferred?.let { engine.voice = it }
    }

    fun speak(text: String, rate: Float) {
        val engine = tts ?: return
        if (text.isBlank()) return
        engine.stop()
        engine.setSpeechRate(rate)
        engine.speak(text.trim(), TextToSpeech.QUEUE_FLUSH, null, null)
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.shutdown()
        tts = null
    }
}
```

- [ ] **Step 2: Commit**

```bash
git add android/app/src/main/java/com/example/wordreview/service/TtsService.kt
git commit -m "feat(android): add TextToSpeech wrapper service"
```

---

### Task 9: Implement PDF rendering service

**Files:**
- Create: `android/app/src/main/java/com/example/wordreview/service/PdfRenderService.kt`

- [ ] **Step 1: Create PDF render service**

`android/app/src/main/java/com/example/wordreview/service/PdfRenderService.kt`:
```kotlin
package com.example.wordreview.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileNotFoundException

class PdfRenderService(private val context: Context) {
    private val cache = mutableMapOf<String, Bitmap>()

    fun renderPage(scriptPdf: String, pageNumber: Int, width: Int = 800): Bitmap? {
        val cacheKey = "$scriptPdf#$pageNumber@$width"
        cache[cacheKey]?.let { return it }

        val file = resolvePdfFile(scriptPdf) ?: return null
        val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = PdfRenderer(descriptor)
        val pageIndex = (pageNumber - 1).coerceIn(0, renderer.pageCount - 1)
        val page = renderer.openPage(pageIndex)
        val height = (width.toFloat() / page.width * page.height).toInt()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        page.close()
        renderer.close()
        descriptor.close()

        cache[cacheKey] = bitmap
        return bitmap
    }

    private fun resolvePdfFile(name: String): File? {
        val candidates = listOf(
            File(context.filesDir, name),
            File(context.filesDir.parentFile, name),
            File(context.getExternalFilesDir(null), name)
        )
        return candidates.firstOrNull { it.exists() }
            ?: throw FileNotFoundException("PDF not found: $name")
    }

    fun clearCache() {
        cache.values.forEach { it.recycle() }
        cache.clear()
    }
}
```

- [ ] **Step 2: Commit**

```bash
git add android/app/src/main/java/com/example/wordreview/service/PdfRenderService.kt
git commit -m "feat(android): add PdfRenderer wrapper for page images"
```

---

### Task 10: Implement settings DataStore

**Files:**
- Create: `android/app/src/main/java/com/example/wordreview/data/local/SettingsDataStore.kt`

- [ ] **Step 1: Create settings store**

`android/app/src/main/java/com/example/wordreview/data/local/SettingsDataStore.kt`:
```kotlin
package com.example.wordreview.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsDataStore(private val context: Context) {
    private val speechRateKey = floatPreferencesKey("speech_rate")
    private val importUriKey = stringPreferencesKey("import_uri")

    val speechRate: Flow<Float> = context.dataStore.data.map { prefs ->
        prefs[speechRateKey] ?: 0.8f
    }

    val importUri: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[importUriKey]
    }

    suspend fun setSpeechRate(rate: Float) {
        context.dataStore.edit { prefs ->
            prefs[speechRateKey] = rate.coerceIn(0.4f, 1.4f)
        }
    }

    suspend fun setImportUri(uri: String?) {
        context.dataStore.edit { prefs ->
            if (uri == null) prefs.remove(importUriKey)
            else prefs[importUriKey] = uri
        }
    }
}
```

- [ ] **Step 2: Commit**

```bash
git add android/app/src/main/java/com/example/wordreview/data/local/SettingsDataStore.kt
git commit -m "feat(android): add DataStore-backed settings"
```


## Phase 6: Dependency Injection and Navigation

### Task 11: Add Hilt modules

**Files:**
- Create: `android/app/src/main/java/com/example/wordreview/di/AppModule.kt`

- [ ] **Step 1: Create Hilt module**

`android/app/src/main/java/com/example/wordreview/di/AppModule.kt`:
```kotlin
package com.example.wordreview.di

import android.content.Context
import com.example.wordreview.data.local.JsonDataSource
import com.example.wordreview.data.local.SettingsDataStore
import com.example.wordreview.data.repository.ItemRepository
import com.example.wordreview.data.repository.ProgressRepository
import com.example.wordreview.domain.scheduler.ReviewScheduler
import com.example.wordreview.service.PdfRenderService
import com.example.wordreview.service.TtsService
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideJsonDataSource(@ApplicationContext context: Context): JsonDataSource =
        JsonDataSource(context)

    @Provides
    @Singleton
    fun provideItemRepository(dataSource: JsonDataSource): ItemRepository =
        ItemRepository(dataSource)

    @Provides
    @Singleton
    fun provideProgressRepository(dataSource: JsonDataSource): ProgressRepository =
        ProgressRepository(dataSource)

    @Provides
    @Singleton
    fun provideSettingsDataStore(@ApplicationContext context: Context): SettingsDataStore =
        SettingsDataStore(context)

    @Provides
    @Singleton
    fun provideTtsService(@ApplicationContext context: Context): TtsService =
        TtsService(context)

    @Provides
    @Singleton
    fun providePdfRenderService(@ApplicationContext context: Context): PdfRenderService =
        PdfRenderService(context)

    @Provides
    @Singleton
    fun provideReviewScheduler(): ReviewScheduler = ReviewScheduler()
}
```

- [ ] **Step 2: Commit**

```bash
git add android/app/src/main/java/com/example/wordreview/di
git commit -m "feat(android): add Hilt dependency injection module"
```

---

### Task 12: Implement navigation host

**Files:**
- Create: `android/app/src/main/java/com/example/wordreview/ui/AppNavHost.kt`
- Create: `android/app/src/main/java/com/example/wordreview/ui/theme/Color.kt`
- Create: `android/app/src/main/java/com/example/wordreview/ui/theme/Theme.kt`
- Create: `android/app/src/main/java/com/example/wordreview/ui/theme/Type.kt`

- [ ] **Step 1: Create theme files**

`android/app/src/main/java/com/example/wordreview/ui/theme/Color.kt`:
```kotlin
package com.example.wordreview.ui.theme

import androidx.compose.ui.graphics.Color

val Teal = Color(0xFF0D9488)
val Mint = Color(0xFFD1FAE5)
val Ink = Color(0xFF1F2937)
val Muted = Color(0xFF6B7280)
```

`android/app/src/main/java/com/example/wordreview/ui/theme/Theme.kt`:
```kotlin
package com.example.wordreview.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColors = lightColorScheme(
    primary = Teal,
    secondary = Mint,
    onSurface = Ink
)

@Composable
fun WordReviewTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) darkColorScheme(primary = Teal) else LightColors,
        typography = Typography,
        content = content
    )
}
```

`android/app/src/main/java/com/example/wordreview/ui/theme/Type.kt`:
```kotlin
package com.example.wordreview.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Typography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 18.sp,
        lineHeight = 26.sp
    )
)
```

- [ ] **Step 2: Create navigation host**

`android/app/src/main/java/com/example/wordreview/ui/AppNavHost.kt`:
```kotlin
package com.example.wordreview.ui

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.wordreview.ui.bank.BankScreen
import com.example.wordreview.ui.review.ReviewScreen
import com.example.wordreview.ui.settings.SettingsScreen

sealed class Screen(val route: String) {
    data object Review : Screen("review")
    data object Bank : Screen("bank")
    data object Settings : Screen("settings")
}

@Composable
fun AppNavHost() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = Screen.Review.route) {
        composable(Screen.Review.route) {
            ReviewScreen(
                onOpenBank = { navController.navigate(Screen.Bank.route) },
                onOpenSettings = { navController.navigate(Screen.Settings.route) }
            )
        }
        composable(Screen.Bank.route) {
            BankScreen(onBack = { navController.popBackStack() })
        }
        composable(Screen.Settings.route) {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
    }
}
```

- [ ] **Step 3: Commit**

```bash
git add android/app/src/main/java/com/example/wordreview/ui
git commit -m "feat(android): add Compose theme and navigation host"
```


## Phase 7: Review Screen

### Task 13: Implement ReviewViewModel

**Files:**
- Create: `android/app/src/main/java/com/example/wordreview/ui/review/ReviewViewModel.kt`

- [ ] **Step 1: Create ViewModel**

`android/app/src/main/java/com/example/wordreview/ui/review/ReviewViewModel.kt`:
```kotlin
package com.example.wordreview.ui.review

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.wordreview.data.local.SettingsDataStore
import com.example.wordreview.data.repository.ItemRepository
import com.example.wordreview.data.repository.ProgressRepository
import com.example.wordreview.domain.model.Rating
import com.example.wordreview.domain.model.ReviewItem
import com.example.wordreview.domain.model.ReviewProgress
import com.example.wordreview.domain.scheduler.ReviewScheduler
import com.example.wordreview.service.PdfRenderService
import com.example.wordreview.service.TtsService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class ReviewUiState(
    val isLoading: Boolean = true,
    val currentItem: ReviewItem? = null,
    val currentIndex: Int = 0,
    val totalDue: Int = 0,
    val showAnswer: Boolean = false,
    val pageBitmap: Bitmap? = null,
    val isSpeaking: Boolean = false,
    val isRetryMode: Boolean = false,
    val finished: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class ReviewViewModel @Inject constructor(
    private val itemRepository: ItemRepository,
    private val progressRepository: ProgressRepository,
    private val settingsDataStore: SettingsDataStore,
    private val scheduler: ReviewScheduler,
    private val ttsService: TtsService,
    private val pdfRenderService: PdfRenderService
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReviewUiState())
    val uiState: StateFlow<ReviewUiState> = _uiState

    private var items: List<ReviewItem> = emptyList()
    private var progressMap: MutableMap<String, ReviewProgress> = mutableMapOf()
    private var sessionQueue: List<ReviewItem> = emptyList()

    init {
        viewModelScope.launch {
            ttsService.ready.collect { ready ->
                if (ready) loadSession()
            }
        }
    }

    private fun loadSession() {
        viewModelScope.launch {
            try {
                items = itemRepository.loadItems()
                progressMap = progressRepository.loadProgress().toMutableMap()
                val today = LocalDate.now()
                val due = scheduler.dueItems(items, progressMap, today, limit = 12)
                sessionQueue = due
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    totalDue = due.size,
                    finished = due.isEmpty()
                )
                if (due.isNotEmpty()) showItem(0)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false, error = e.message)
            }
        }
    }

    private fun showItem(index: Int) {
        val item = sessionQueue.getOrNull(index) ?: return
        _uiState.value = _uiState.value.copy(
            currentItem = item,
            currentIndex = index,
            showAnswer = false,
            pageBitmap = null,
            isRetryMode = progressMap[item.id]?.lastReview == LocalDate.now()
        )
        renderPageImage(item)
    }

    private fun renderPageImage(item: ReviewItem) {
        viewModelScope.launch {
            try {
                val bitmap = pdfRenderService.renderPage(item.scriptPdf, item.page.coerceAtLeast(1))
                _uiState.value = _uiState.value.copy(pageBitmap = bitmap)
            } catch (e: Exception) {
                // Leave bitmap null; UI shows placeholder.
            }
        }
    }

    fun toggleAnswer() {
        _uiState.value = _uiState.value.copy(showAnswer = !_uiState.value.showAnswer)
    }

    fun speakWord() {
        val item = _uiState.value.currentItem ?: return
        speak(item.word)
    }

    fun speakSentence() {
        val item = _uiState.value.currentItem ?: return
        speak(item.sentence)
    }

    private fun speak(text: String) {
        viewModelScope.launch {
            val rate = settingsDataStore.speechRate.first()
            ttsService.speak(text, rate)
            _uiState.value = _uiState.value.copy(isSpeaking = true)
            // Reset speaking indicator after a rough delay; TTS lacks a simple callback in this wrapper.
            kotlinx.coroutines.delay(1500)
            _uiState.value = _uiState.value.copy(isSpeaking = false)
        }
    }

    fun rate(rating: Rating) {
        val item = _uiState.value.currentItem ?: return
        val today = LocalDate.now()
        val currentProgress = progressMap[item.id]
            ?: ReviewProgress(item.id, 0, 0, 0, today, null, null, emptyList())
        val updated = scheduler.applyRating(currentProgress, rating, today)
        progressMap[item.id] = updated

        viewModelScope.launch {
            progressRepository.saveProgress(progressMap)
            val nextIndex = _uiState.value.currentIndex + 1
            if (nextIndex >= sessionQueue.size) {
                _uiState.value = _uiState.value.copy(finished = true, currentItem = null)
            } else {
                showItem(nextIndex)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        ttsService.stop()
        pdfRenderService.clearCache()
    }
}
```

- [ ] **Step 2: Commit**

```bash
git add android/app/src/main/java/com/example/wordreview/ui/review/ReviewViewModel.kt
git commit -m "feat(android): add ReviewViewModel"
```

---

### Task 14: Implement shared UI components

**Files:**
- Create: `android/app/src/main/java/com/example/wordreview/ui/components/AudioControls.kt`
- Create: `android/app/src/main/java/com/example/wordreview/ui/components/RatingBar.kt`

- [ ] **Step 1: Create audio controls**

`android/app/src/main/java/com/example/wordreview/ui/components/AudioControls.kt`:
```kotlin
package com.example.wordreview.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun AudioControls(
    isSpeaking: Boolean,
    speechRate: Float,
    wordEnabled: Boolean,
    sentenceEnabled: Boolean,
    onSpeakWord: () -> Unit,
    onSpeakSentence: () -> Unit,
    onRateChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = onSpeakWord, enabled = wordEnabled && !isSpeaking) {
                Text("单词读音")
            }
            Spacer(modifier = Modifier.width(12.dp))
            Button(onClick = onSpeakSentence, enabled = sentenceEnabled && !isSpeaking) {
                Text("原句读音")
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("语速", style = MaterialTheme.typography.bodyMedium)
            Spacer(modifier = Modifier.width(8.dp))
            Slider(
                value = speechRate,
                onValueChange = onRateChange,
                valueRange = 0.4f..1.4f,
                steps = 19,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("%.2fx".format(speechRate), style = MaterialTheme.typography.bodyMedium)
        }
    }
}
```

- [ ] **Step 2: Create rating bar**

`android/app/src/main/java/com/example/wordreview/ui/components/RatingBar.kt`:
```kotlin
package com.example.wordreview.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.wordreview.domain.model.Rating

@Composable
fun RatingBar(enabled: Boolean, onRate: (Rating) -> Unit) {
    Row {
        Button(onClick = { onRate(Rating.AGAIN) }, enabled = enabled) {
            Text("不会")
        }
        Spacer(modifier = Modifier.width(8.dp))
        Button(onClick = { onRate(Rating.HARD) }, enabled = enabled) {
            Text("有点会")
        }
        Spacer(modifier = Modifier.width(8.dp))
        Button(onClick = { onRate(Rating.GOOD) }, enabled = enabled) {
            Text("会了")
        }
        Spacer(modifier = Modifier.width(8.dp))
        Button(onClick = { onRate(Rating.EASY) }, enabled = enabled) {
            Text("太简单")
        }
    }
}
```

- [ ] **Step 3: Commit**

```bash
git add android/app/src/main/java/com/example/wordreview/ui/components
git commit -m "feat(android): add audio controls and rating bar components"
```


### Task 15: Implement ReviewScreen

**Files:**
- Create: `android/app/src/main/java/com/example/wordreview/ui/review/ReviewScreen.kt`

- [ ] **Step 1: Update ReviewViewModel to expose speech rate**

Modify `android/app/src/main/java/com/example/wordreview/ui/review/ReviewViewModel.kt`.

Add after `_uiState` declaration:
```kotlin
private val _speechRate = MutableStateFlow(0.8f)
val speechRate: StateFlow<Float> = _speechRate
```

In the `init` block, add:
```kotlin
viewModelScope.launch {
    settingsDataStore.speechRate.collect { _speechRate.value = it }
}
```

Add function:
```kotlin
fun setSpeechRate(rate: Float) {
    viewModelScope.launch { settingsDataStore.setSpeechRate(rate) }
}
```

- [ ] **Step 2: Create ReviewScreen**

`android/app/src/main/java/com/example/wordreview/ui/review/ReviewScreen.kt`:
```kotlin
package com.example.wordreview.ui.review

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.wordreview.ui.components.AudioControls
import com.example.wordreview.ui.components.RatingBar

@Composable
fun ReviewScreen(
    onOpenBank: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: ReviewViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val speechRate by viewModel.speechRate.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Word Review", style = MaterialTheme.typography.headlineLarge)
            Row {
                Button(onClick = onOpenBank) { Text("词库") }
                Spacer(modifier = androidx.compose.ui.Modifier.width(8.dp))
                Button(onClick = onOpenSettings) { Text("设置") }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        when {
            state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            state.finished -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("今日复习完成！", style = MaterialTheme.typography.headlineLarge)
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = onOpenBank) { Text("去词库看看") }
            }
            state.error != null -> Text("加载失败：${state.error}", color = MaterialTheme.colorScheme.error)
            state.currentItem != null -> {
                val item = state.currentItem!!
                Text("No. ${item.no}", style = MaterialTheme.typography.bodyMedium)
                Text(item.word, style = MaterialTheme.typography.headlineLarge)
                Spacer(modifier = Modifier.height(8.dp))
                Text(item.question, style = MaterialTheme.typography.bodyLarge)
                Spacer(modifier = Modifier.height(16.dp))

                AudioControls(
                    isSpeaking = state.isSpeaking,
                    speechRate = speechRate,
                    wordEnabled = true,
                    sentenceEnabled = item.sentence.isNotBlank(),
                    onSpeakWord = { viewModel.speakWord() },
                    onSpeakSentence = { viewModel.speakSentence() },
                    onRateChange = { viewModel.setSpeechRate(it) }
                )

                Spacer(modifier = Modifier.height(16.dp))

                if (item.sentence.isNotBlank()) {
                    Text("原句", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${item.speaker}: ${item.sentence}",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }

                Button(onClick = { viewModel.toggleAnswer() }) {
                    Text(if (state.showAnswer) "隐藏答案" else "看答案")
                }

                if (state.showAnswer) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("故事义：${item.storyAnswer}", style = MaterialTheme.typography.bodyLarge)
                    if (item.sceneHint.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("提示：${item.sceneHint}", style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    RatingBar(enabled = !state.isSpeaking, onRate = { viewModel.rate(it) })
                }

                Spacer(modifier = Modifier.height(16.dp))

                state.pageBitmap?.let { bitmap ->
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Page image",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
```

- [ ] **Step 3: Commit**

```bash
git add android/app/src/main/java/com/example/wordreview/ui/review
git commit -m "feat(android): add review screen with audio and rating"
```


## Phase 8: Bank and Settings Screens

### Task 16: Implement BankScreen

**Files:**
- Create: `android/app/src/main/java/com/example/wordreview/ui/bank/BankViewModel.kt`
- Create: `android/app/src/main/java/com/example/wordreview/ui/bank/BankScreen.kt`

- [ ] **Step 1: Create BankViewModel**

`android/app/src/main/java/com/example/wordreview/ui/bank/BankViewModel.kt`:
```kotlin
package com.example.wordreview.ui.bank

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.wordreview.data.repository.ItemRepository
import com.example.wordreview.domain.model.ReviewItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class BankViewModel @Inject constructor(
    private val itemRepository: ItemRepository
) : ViewModel() {

    private val _items = MutableStateFlow<List<ReviewItem>>(emptyList())
    val items: StateFlow<List<ReviewItem>> = _items

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query

    init {
        loadItems()
    }

    fun loadItems() {
        viewModelScope.launch {
            _items.value = itemRepository.loadItems()
        }
    }

    fun setQuery(value: String) {
        _query.value = value
    }

    fun filteredItems(): List<ReviewItem> {
        val q = _query.value.lowercase()
        return if (q.isBlank()) _items.value else _items.value.filter {
            it.word.lowercase().contains(q) || it.sentence.lowercase().contains(q)
        }
    }

    fun updateItem(updated: ReviewItem) {
        viewModelScope.launch {
            val newList = _items.value.map { if (it.id == updated.id) updated else it }
            itemRepository.saveItems(newList)
            _items.value = newList
        }
    }
}
```

- [ ] **Step 2: Create BankScreen**

`android/app/src/main/java/com/example/wordreview/ui/bank/BankScreen.kt`:
```kotlin
package com.example.wordreview.ui.bank

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.wordreview.domain.model.ReviewItem

@Composable
fun BankScreen(onBack: () -> Unit, viewModel: BankViewModel = hiltViewModel()) {
    val items by viewModel.items.collectAsState()
    val query by viewModel.query.collectAsState()

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Button(onClick = onBack) { Text("返回") }
        OutlinedTextField(
            value = query,
            onValueChange = { viewModel.setQuery(it) },
            label = { Text("搜索单词或句子") },
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
        )
        LazyColumn {
            items(viewModel.filteredItems()) { item ->
                BankItemCard(item = item, onClick = { /* TODO: open editor dialog */ })
            }
        }
    }
}

@Composable
private fun BankItemCard(item: ReviewItem, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text("${item.no}. ${item.word}")
            Text(item.episode)
            Text(item.sentence)
        }
    }
}
```

- [ ] **Step 3: Commit**

```bash
git add android/app/src/main/java/com/example/wordreview/ui/bank
git commit -m "feat(android): add bank screen with search"
```

---

### Task 17: Implement SettingsScreen with data import

**Files:**
- Create: `android/app/src/main/java/com/example/wordreview/ui/settings/SettingsViewModel.kt`
- Create: `android/app/src/main/java/com/example/wordreview/ui/settings/SettingsScreen.kt`

- [ ] **Step 1: Create SettingsViewModel**

`android/app/src/main/java/com/example/wordreview/ui/settings/SettingsViewModel.kt`:
```kotlin
package com.example.wordreview.ui.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.wordreview.data.local.JsonDataSource
import com.example.wordreview.data.local.SettingsDataStore
import com.example.wordreview.data.repository.ItemRepository
import com.example.wordreview.data.repository.ProgressRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val itemRepository: ItemRepository,
    private val progressRepository: ProgressRepository,
    private val jsonDataSource: JsonDataSource,
    private val settingsDataStore: SettingsDataStore
) : ViewModel() {

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    fun importItemsJson(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                copyUriToFile(context, uri, File(context.filesDir, "data/items.json"))
                val items = itemRepository.loadItems()
                _message.value = "已导入 ${items.size} 张词卡"
            } catch (e: Exception) {
                _message.value = "导入失败：${e.message}"
            }
        }
    }

    fun importProgressJson(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                copyUriToFile(context, uri, File(context.filesDir, "data/progress.json"))
                val progress = progressRepository.loadProgress()
                _message.value = "已导入 ${progress.size} 条进度"
            } catch (e: Exception) {
                _message.value = "导入失败：${e.message}"
            }
        }
    }

    fun importPdf(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                val name = uri.lastPathSegment ?: "imported.pdf"
                val dest = File(context.filesDir, name)
                copyUriToFile(context, uri, dest)
                _message.value = "已导入 PDF：$name"
            } catch (e: Exception) {
                _message.value = "导入失败：${e.message}"
            }
        }
    }

    fun clearProgress() {
        viewModelScope.launch {
            progressRepository.saveProgress(emptyMap())
            _message.value = "进度已清空"
        }
    }

    fun clearMessage() {
        _message.value = null
    }

    private fun copyUriToFile(context: Context, uri: Uri, dest: File) {
        dest.parentFile?.mkdirs()
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { output ->
                input.copyTo(output)
            }
        } ?: throw IllegalStateException("无法打开文件")
    }
}
```

- [ ] **Step 2: Create SettingsScreen**

`android/app/src/main/java/com/example/wordreview/ui/settings/SettingsScreen.kt`:
```kotlin
package com.example.wordreview.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

@Composable
fun SettingsScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val message by viewModel.message.collectAsState()

    val pickItems = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { viewModel.importItemsJson(context, it) }
    }
    val pickProgress = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { viewModel.importProgressJson(context, it) }
    }
    val pickPdf = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { viewModel.importPdf(context, it) }
    }

    LaunchedEffect(message) {
        if (message != null) {
            kotlinx.coroutines.delay(2500)
            viewModel.clearMessage()
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Button(onClick = onBack) { Text("返回") }
        Spacer(modifier = Modifier.height(16.dp))
        Text("数据导入", style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
        Spacer(modifier = Modifier.height(8.dp))
        Button(onClick = { pickItems.launch("application/json") }) { Text("导入 items.json") }
        Spacer(modifier = Modifier.height(8.dp))
        Button(onClick = { pickProgress.launch("application/json") }) { Text("导入 progress.json") }
        Spacer(modifier = Modifier.height(8.dp))
        Button(onClick = { pickPdf.launch("application/pdf") }) { Text("导入台词本 PDF") }
        Spacer(modifier = Modifier.height(24.dp))
        Text("危险操作", style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
        Spacer(modifier = Modifier.height(8.dp))
        Button(onClick = { viewModel.clearProgress() }) { Text("清空复习进度") }
        Spacer(modifier = Modifier.height(16.dp))
        message?.let { Text(it) }
    }
}
```

- [ ] **Step 3: Commit**

```bash
git add android/app/src/main/java/com/example/wordreview/ui/settings
git commit -m "feat(android): add settings screen with JSON/PDF import"
```


## Phase 9: Integration and Manual Testing

### Task 18: Verify end-to-end build

**Files:**
- Run: `./gradlew :app:assembleDebug`

- [ ] **Step 1: Build debug APK**

```bash
cd android && ./gradlew :app:assembleDebug
```

Expected output ends with `BUILD SUCCESSFUL` and produces:
```text
android/app/build/outputs/apk/debug/app-debug.apk
```

- [ ] **Step 2: Commit build verification note**

No code changes to commit; this is a manual verification step.

---

### Task 19: Copy existing data into the Android app for first run

**Files:**
- Source: `review_system/data/items.json`
- Source: `review_system/data/progress.json`
- Source: `p1(full permission).pdf` ... `p7(full permission).pdf`

- [ ] **Step 1: Push JSON and PDFs to device via adb**

```bash
adb shell mkdir -p /sdcard/Android/data/com.example.wordreview/files/data
adb push review_system/data/items.json /sdcard/Android/data/com.example.wordreview/files/data/
adb push review_system/data/progress.json /sdcard/Android/data/com.example.wordreview/files/data/
adb push "p1(full permission).pdf" /sdcard/Android/data/com.example.wordreview/files/
adb push "p2(full permission).pdf" /sdcard/Android/data/com.example.wordreview/files/
adb push "p3(full permission).pdf" /sdcard/Android/data/com.example.wordreview/files/
adb push "p4(full permission).pdf" /sdcard/Android/data/com.example.wordreview/files/
adb push "p5(full permission).pdf" /sdcard/Android/data/com.example.wordreview/files/
adb push "p6(full permission).pdf" /sdcard/Android/data/com.example.wordreview/files/
adb push "p7(full permission).pdf" /sdcard/Android/data/com.example.wordreview/files/
```

- [ ] **Step 2: Alternative in-app import**

If `adb` is not available, install the APK, open Settings, and use the buttons to import:
1. `items.json`
2. `progress.json`
3. each `p*.pdf`

- [ ] **Step 3: Manual test checklist**

Open the app and verify:
- [ ] Review screen loads and shows the first due card
- [ ] Tap「单词读音」and「原句读音」; audio plays
- [ ] Drag speech rate slider; audio speed changes
- [ ] Tap「看答案」; answer and rating buttons appear
- [ ] Tap a rating; app advances to next card
- [ ] After 12 cards or no more due cards, "今日复习完成" shows
- [ ] Bank screen search filters items by word or sentence
- [ ] Settings import picks `items.json` and refreshes the bank
- [ ] Page image renders for cards with matching PDF and page number

---

## Self-Review

### 1. Spec coverage

| Requirement | Task |
|---|---|
| Native Android Pad client | Tasks 1-2 (project setup) |
| Import existing `items.json` / `progress.json` | Tasks 3-5, 17 |
| Daily review queue with limit | Task 7 (`ReviewScheduler.dueItems`) |
| Rating-driven scheduling (again/hard/good/easy) | Task 7 (`ReviewScheduler.applyRating`) |
| TTS for word and sentence | Task 8 (`TtsService`) + Task 14-15 |
| Adjustable speech rate | Task 10 (`SettingsDataStore`) + Task 14-15 |
| Display sentence context and page image | Task 9 (`PdfRenderService`) + Task 15 |
| Word bank / search | Task 16 |
| Settings / import | Task 17 |

**Gap:** Bank item editing is not implemented. The card in `BankScreen` shows a clickable card but the `onClick` is a no-op. This is acceptable for the MVP; add a follow-up task to open an editor dialog.

### 2. Placeholder scan

No `TBD`, `TODO`, or vague instructions remain in code blocks. The only soft spot is the bank card `onClick = { /* TODO: open editor dialog */ }`, which is explicitly flagged as a follow-up gap.

### 3. Type consistency

- `ReviewItem` fields match `ItemDto` via `Mapper.kt`
- `ReviewProgress` uses `LocalDate` consistently
- `Rating` enum maps to lowercase strings for JSON compatibility
- `JsonDataSource` reads/writes `ItemsFileDto` and `ProgressDto`

### 4. Known simplifications

- `TtsService` does not surface a real `onUtteranceProgressListener`; the "speaking" indicator uses a fixed delay. Replace with `setOnUtteranceProgressListener` for production.
- `PdfRenderService` keeps bitmaps in an unbounded in-memory cache. For large libraries, switch to disk cache.
- Import copies files to `context.filesDir`. On Android 10+, scoped storage may require `MediaStore` or `SAF` for the source files; the in-app picker already uses SAF.

---

## Execution Handoff

**Plan complete and saved to `docs/superpowers/plans/2026-06-21-android-pad-client.md`.**

Two execution options:

**1. Subagent-Driven (recommended)** - I dispatch a fresh subagent per task, review between tasks, fast iteration.

**2. Inline Execution** - Execute tasks in this session using executing-plans, batch execution with checkpoints for review.

**Which approach?**
