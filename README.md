# Hetkalariya Service

**Tagline:** *All Your Document Tools. One Free Platform.*  
**Package Name:** `com.hetkalariya.service`

A native Android all-in-one PDF, Image, Document, and offline AI toolkit built with **Kotlin**, **Jetpack Compose**, **Material 3**, and free open-source libraries.

## Highlights
- **100% Free & Ad-Free** — No mandatory login, no paid APIs, no advertisements.
- **Offline & Private** — Processing happens locally on your Android device.
- **Light & Dark Mode** — Clean white surface with blue (`#2563EB`) and purple (`#7C3AED`) brand accents.
- **Future AdMob Ready** — Isolated `ads/AdManager.kt` interface with `AdConfig.ADS_ENABLED = false` and `NoOpAdManager` (zero ad SDK dependencies today).

## Included Working Tools (48 Total)

### PDF Tools (27)
1. Merge PDF
2. Split PDF (custom ranges or split every page to ZIP)
3. Compress PDF
4. PDF to Word (`.docx` OpenXML)
5. Word to PDF (`.docx` / `.txt`)
6. PDF to Excel (`.xlsx` OpenXML)
7. Excel to PDF (`.xlsx` / `.csv`)
8. PDF to PowerPoint (`.pptx` OpenXML)
9. PowerPoint to PDF (`.pptx`)
10. PDF to JPG
11. JPG to PDF
12. PDF to PNG
13. PNG to PDF
14. Rotate PDF
15. Organize PDF
16. Remove PDF Pages
17. Extract PDF Pages
18. Add Page Numbers
19. Add Watermark
20. Add Signature (interactive touch drawing canvas)
21. Edit PDF (add text annotations)
22. Crop PDF
23. Repair PDF
24. Protect PDF (128-bit password encryption)
25. Unlock PDF
26. Redact PDF (permanent black-out + rasterization)
27. Compare PDF (diff summary + PDF report)

### Image Tools (8)
- Compress Image, Resize Image, Crop Image, JPG to PNG, PNG to JPG, WebP to JPG, Rotate/Flip Image, Image to PDF

### Document Tools (8)
- Document Scanner (camera + B&W/Enhanced/Grayscale filters)
- OCR (on-device ML Kit)
- Image to Text
- Text to PDF
- Resume Maker
- Invoice Generator
- Certificate Generator
- Word Counter (live stats + keyword frequency)

### AI Tools (5 — Offline / On-Device)
- PDF Summarizer (TF-IDF extractive summary + PDF export)
- PDF Translator (on-device ML Kit translation)
- Ask Questions from PDF (BM25 passage QA with page citations)
- Extract Tables (preview + `.xlsx` & `.csv` export)
- Extract Text (copy / share / save `.txt`)

## Tech Stack
- Kotlin `1.9.24`, AGP `8.5.2`, Gradle `8.8`
- Jetpack Compose BOM `2024.09.00` + Material 3 + Navigation Compose `2.8.2`
- `com.tom-roush:pdfbox-android:2.0.27.0` (Apache 2.0)
- `com.google.mlkit:text-recognition:16.0.1` (offline OCR)
- `com.google.mlkit:translate:17.0.3` (on-device translation)
- Zero-dependency pure-Kotlin OpenXML converter (`OpenXmlConverter.kt`)
- SQLiteOpenHelper for file history & recently used tools

## Building APKs
```bash
# Debug APK
gradle assembleDebug

# Signed Release APK (configured via keystore.properties)
gradle assembleRelease
```

> **Security Note:** Replace the generated `release.keystore` and `keystore.properties` with your own private production keystore before publishing to Google Play.
