# Independent Makers Marketplace (Spring Boot / Lab 02)

A Spring Boot REST API for managing a directory of independent sellers (`SellerProfile`) and their product listings (`Product`), backed by a persistent H2 relational database via Spring Data JPA.

## Tech Stack
- **Java**: 17 (compiled and verified with JDK 24)
- **Spring Boot**: 3.4.3 (`web`, `validation`, `data-jpa`)
- **Database**: H2 file-backed relational database (`jdbc:h2:file:./data/marketplace`)

## Project Structure
```text
src/main/java/edu/sst/independentmakersmarketplace/
├── IndependentMakersMarketplaceApplication.java
├── controller/
│   ├── ProductController.java
│   └── SellerProfileController.java
├── dto/
│   ├── ProductCreateRequest.java
│   ├── ProductPatchRequest.java
│   ├── ProductReplaceRequest.java
│   ├── ProductResponse.java
│   ├── SellerProfileCreateRequest.java
│   ├── SellerProfilePatchRequest.java
│   ├── SellerProfileReplaceRequest.java
│   └── SellerProfileResponse.java
├── entity/
│   ├── Product.java
│   └── SellerProfile.java
├── repository/
│   ├── ProductRepository.java
│   └── SellerProfileRepository.java
└── service/
    ├── ProductService.java
    └── SellerProfileService.java
```

## Setup & Database Instructions

### 1. Run the application
```bash
mvn spring-boot:run
```
Or build and run the executable JAR:
```bash
mvn clean package -DskipTests
java -jar target/independent-makers-marketplace-0.0.1-SNAPSHOT.jar
```
The server starts on `http://localhost:8080`.

### 2. Database Configuration
Configured in `src/main/resources/application.properties`:
- **JDBC URL**: `jdbc:h2:file:./data/marketplace` (file-backed so records **survive restarts**)
- **Username**: `sa`
- **Password**: *(empty)*
- **DDL mode**: `update`
- **H2 Console**: `http://localhost:8080/h2-console`

The `data/` directory is ignored by `.gitignore` so local database files are not committed.

## DTO & Update Design Decisions
- **Separate DTOs per operation**: Each resource uses `CreateRequest`, `ReplaceRequest`, `PatchRequest`, and `Response` classes in `edu.sst.independentmakersmarketplace.dto`. Entities stay strictly inside the persistence and service layers.
- **ID preservation**: Generated IDs are never accepted in request DTOs and are preserved across `PUT` and `PATCH`.
- **Tags normalization**: Tags are passed as `List<String>` in DTOs and persisted as `LinkedHashSet<String>` via `@ElementCollection` (trimmed and deduplicated case-insensitively). Blank or `null` tag entries return `400 Bad Request`.
- **`PUT` (full replace)**: Requires all editable fields (`@NotBlank` / `@NotNull`) and replaces the resource's full editable state.
- **`PATCH` (partial update & explicit `null` handling)**: Only non-`null` fields are validated and applied. Both **omitted fields and explicit `null` values** leave the existing stored value unchanged. Supplying a blank string (e.g., `""` or `"   "`) for a text field returns `400 Bad Request`.
- **Relationship & owner checks**: `Product` owns a `@ManyToOne(optional = false)` link to `SellerProfile` via `owner_id`. Creating/updating a listing with an unknown `ownerId` or calling `GET /api/listings/by-owner/{ownerId}` for a missing profile returns `404 Not Found`.

## API Endpoints

### Seller Profiles (`/api/profiles`)
| Method | Path | Service Method | Success Status |
| --- | --- | --- | --- |
| `POST` | `/api/profiles` | `create` | `201 Created` |
| `GET` | `/api/profiles` | `findAll` | `200 OK` |
| `GET` | `/api/profiles/{id}` | `findById` | `200 OK` |
| `PUT` | `/api/profiles/{id}` | `replace` | `200 OK` |
| `PATCH` | `/api/profiles/{id}` | `patch` | `200 OK` |
| `GET` | `/api/profiles/search?tag={tag}` | `searchByTag` | `200 OK` |

### Product Listings (`/api/listings`)
| Method | Path | Service Method | Success Status |
| --- | --- | --- | --- |
| `POST` | `/api/listings` | `create` | `201 Created` |
| `GET` | `/api/listings` | `findAll` | `200 OK` |
| `GET` | `/api/listings/{id}` | `findById` | `200 OK` |
| `PUT` | `/api/listings/{id}` | `replace` | `200 OK` |
| `PATCH` | `/api/listings/{id}` | `patch` | `200 OK` |
| `GET` | `/api/listings/search?tag={tag}` | `searchByTag` | `200 OK` |
| `GET` | `/api/listings/by-owner/{ownerId}` | `findByOwnerId` | `200 OK` |

### Error Status Codes
- `400 Bad Request`: invalid email format, blank required field, blank tag or blank search `tag`, invalid `ownerId`
- `404 Not Found`: missing profile ID, missing listing ID, or unknown `ownerId`
- `409 Conflict`: duplicate contact email (case-insensitive)

## Endpoint Examples

### Create a seller profile
```bash
curl -X POST http://localhost:8080/api/profiles \
  -H "Content-Type: application/json" \
  -d '{
    "shopName": "Clay Studio",
    "email": "clay@example.test",
    "description": "Makes ceramic kitchenware",
    "tags": ["ceramics"]
  }'
```

### Create a product listing
```bash
curl -X POST http://localhost:8080/api/listings \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Glazed tea mug",
    "description": "Handmade blue stoneware mug",
    "tags": ["drinkware"],
    "ownerId": 1
  }'
```

### Case-insensitive tag search
```bash
curl "http://localhost:8080/api/profiles/search?tag=CeRaMiCs"
curl "http://localhost:8080/api/listings/search?tag=DRINKWARE"
```

### Retrieve listings by owner
```bash
curl http://localhost:8080/api/listings/by-owner/1
```

### Partial update (explicit `null` preserves existing value)
```bash
curl -X PATCH http://localhost:8080/api/profiles/1 \
  -H "Content-Type: application/json" \
  -d '{
    "shopName": null,
    "description": "Patched ceramic studio"
  }'
```

## Verification Results
All 26 automated API checks passed against the packaged JAR with a persistent file-backed H2 database:
- Created **Clay Studio** (`201`) with tag deduplication (`["ceramics", "Ceramics"]` → `["ceramics"]`)
- Created **Glazed tea mug** (`201`) linked to owner ID `1`
- Listed and retrieved both resources by ID (`200`) with DTO fields
- Verified mixed-case tag search (`CeRaMiCs`, `DRINKWARE` → `200`, distinct match), no-match search (`[]`, `200`), and blank search tag (`400`)
- Verified `GET /api/listings/by-owner/1` (`200`) and unknown owner `999` (`404`)
- Verified duplicate email ignoring case (`409`), invalid profile payload (`400`), unknown owner on create (`404`), and missing profile/listing IDs (`404`)
- Verified `PATCH` preserves fields when omitted or explicitly set to `null` (`200`)
- Verified `PUT` replaces full editable state while preserving generated IDs (`200`)
- Stopped and restarted the application against the same H2 file DB and verified both records persisted (`200`)

## Postman Collection
Import [postman_collection.json](./postman_collection.json) into Postman to run the full request checklist manually against `http://localhost:8080`.
