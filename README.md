# Universal eBook Conversion Suite

Enterprise-grade Java desktop application for EPUB and eBook conversion, validation, and repair.

---

## Features

### Input Formats
EPUB 2/3, Fixed-Layout EPUB, Corrupt EPUB, PDF (text + scanned), DOCX, DOC, TXT, HTML, XHTML, XML, Markdown, RTF, ODT, MOBI, AZW3, FB2, CBZ, CBR, ZIP archives

### Output Formats
PDF, Searchable PDF, DOCX, TXT, HTML, XHTML, Markdown, EPUB2, EPUB3, Accessible EPUB, MOBI, AZW3, JPEG, PNG, CSV/JSON metadata reports, Extracted images/CSS

### Enterprise Features
- Single file and batch conversion
- Recursive folder processing
- Folder watcher mode (auto-convert on file drop)
- Conversion queue with pause/resume/cancel
- Resume failed jobs after restart
- Multi-threaded processing
- Job history with CSV export
- OCR for scanned PDFs
- EPUB validation and accessibility reports
- Corrupt file recovery
- Dark/light theme
- Fully offline — no cloud dependencies

---

## Requirements

- Java 22+
- Maven 3.9+
- (Optional) Tesseract OCR for scanned PDFs
- (Optional) Calibre CLI for MOBI/AZW3 conversion

---

## Building

```bash
# Full build with tests
mvn clean package

# Skip tests
mvn clean package -DskipTests

# Generate Javadocs
mvn javadoc:javadoc
```

The build produces:
- `target/universal-ebook-conversion-suite-1.0.0.jar` — fat JAR

---

## Running

```bash
# Run directly
java -Xmx4g -jar target/universal-ebook-conversion-suite-1.0.0.jar

# With custom temp directory
java -Xmx4g -Djava.io.tmpdir=/path/to/temp -jar target/universal-ebook-conversion-suite-1.0.0.jar
```

---

## Project Structure

```
src/main/java/com/ebookconverter/
├── Main.java                           # Application entry point
├── config/
│   └── AppConfig.java                  # JSON-backed settings
├── model/
│   ├── Book.java                       # Universal book model
│   ├── BookMetadata.java               # Format-independent metadata
│   ├── Chapter.java                    # Chapter + ContentBlock
│   ├── BookImage.java                  # Image resource
│   ├── TOCEntry.java                   # TOC tree node
│   ├── ConversionJob.java              # Job lifecycle model
│   ├── ValidationIssue.java            # Validation finding
│   └── enums/
│       ├── InputFormat.java
│       ├── OutputFormat.java
│       ├── ConversionStatus.java
│       └── EPUBVersion.java
├── service/
│   ├── parser/
│   │   ├── ParserStrategy.java         # Interface
│   │   ├── AbstractParser.java         # Base class
│   │   ├── EpubParser.java             # EPUB 2/3 parser
│   │   ├── PdfParser.java              # PDFBox parser
│   │   ├── DocxParser.java             # Apache POI parser
│   │   ├── HtmlParser.java             # JSoup parser
│   │   ├── TxtParser.java              # Plain text parser
│   │   ├── MarkdownParser.java         # flexmark parser
│   │   └── ParserFactory.java
│   ├── converter/
│   │   ├── ConverterStrategy.java      # Interface
│   │   ├── AbstractConverter.java      # Base class
│   │   ├── ToPdfConverter.java         # PDFBox output
│   │   ├── ToEpub3Converter.java       # ZIP-based EPUB3 output
│   │   ├── ToDocxConverter.java        # Apache POI output
│   │   ├── ToHtmlConverter.java        # JSoup output
│   │   ├── ToTxtConverter.java         # Plain text output
│   │   ├── ToMarkdownConverter.java    # Markdown output
│   │   └── ConverterFactory.java
│   ├── recovery/
│   │   ├── RecoveryStrategy.java       # Interface
│   │   └── EpubRecoveryService.java    # ZIP recovery pipeline
│   ├── validation/
│   │   ├── ValidationStrategy.java     # Interface
│   │   └── EpubValidationService.java  # Structural + accessibility
│   ├── ocr/
│   │   ├── OCRService.java             # Interface
│   │   └── TesseractOCRService.java    # Tess4J implementation
│   ├── queue/
│   │   └── ConversionQueueManager.java # Thread pool + job lifecycle
│   └── watchfolder/
│       └── FolderWatcherService.java   # Java WatchService wrapper
├── repository/
│   ├── DatabaseManager.java            # SQLite connection + schema
│   └── JobRepository.java              # Job CRUD operations
├── report/
│   └── ConversionReportGenerator.java  # CSV/JSON report export
├── exception/
│   ├── ConversionException.java
│   ├── ParserException.java
│   ├── ValidationException.java
│   └── RecoveryException.java
├── util/
│   └── FileUtils.java
└── ui/
    ├── MainFrame.java                  # Main window + card layout
    ├── MainMenuBar.java
    ├── MainToolBar.java
    ├── StatusBar.java
    └── panel/
        ├── DashboardPanel.java
        ├── SingleConversionPanel.java
        ├── BatchConversionPanel.java
        ├── QueueManagerPanel.java
        ├── FolderWatcherPanel.java
        ├── JobHistoryPanel.java
        ├── SettingsPanel.java
        └── LogViewerPanel.java
```

---

## Architecture

The application uses a **Strategy + Factory + MVC** architecture:

1. **Parser Layer** — `ParserStrategy` interface with pluggable implementations per format
2. **Universal Book Model** — format-independent intermediate representation
3. **Converter Layer** — `ConverterStrategy` interface converts Book → output format
4. **Recovery Engine** — ZIP-level fallback when EPUB parsing fails
5. **Validation Engine** — structural + accessibility checks on the Book model
6. **Queue Manager** — `ExecutorService`-backed job lifecycle with callbacks
7. **SQLite Persistence** — resume-after-restart, job history
8. **Swing UI** — card-layout navigation, drag-and-drop, real-time progress

---

## Configuration

Settings are saved to `~/.ebookconverter/settings.json`. Key settings:

| Setting | Default | Description |
|---------|---------|-------------|
| `threadCount` | CPU/2 | Concurrent conversion threads |
| `autoRepair` | true | Auto-repair corrupt files |
| `autoValidate` | true | Validate before conversion |
| `resumeOnStartup` | true | Resume incomplete jobs |
| `darkMode` | false | UI theme |
| `calibrePath` | `` | Path to Calibre `ebook-convert` |
| `tesseractPath` | `` | Path to Tesseract data directory |

---

## Adding a New Format

### New Input Format
1. Add to `InputFormat` enum
2. Implement `ParserStrategy`
3. Register in `ParserFactory`

### New Output Format
1. Add to `OutputFormat` enum
2. Implement `ConverterStrategy`
3. Register in `ConverterFactory`

---

## Security

- Fully offline — no network calls
- ZIP Slip protection in all archive extraction paths
- Sanitized file paths
- No user data transmitted anywhere
- Local-only logs and crash reports

---

## License

Enterprise Commercial License — contact sales@ebooksuite.com
