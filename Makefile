.DEFAULT_GOAL := help

.PHONY: help gen gen-openapi gen-web gen-tokens gen-strings infra-up infra-down backend-run backend-build backend-test backend-lint backend-format web-install web-dev web-build web-test web-e2e web-lint ios-build ios-test ios-ci check-ci shell-lint verify

help: ## Hiển thị danh sách các lệnh dùng chung cho toàn dự án
	@grep -E '^[a-zA-Z0-9_-]+:.*?## ' $(MAKEFILE_LIST) | awk 'BEGIN {FS = ":.*?## "}; {printf "  %-16s %s\n", $$1, $$2}'

gen: ## Tái sinh OpenAPI spec, Orval web client, design tokens và String Catalog
	$(MAKE) gen-openapi
	$(MAKE) gen-web
	$(MAKE) gen-tokens
	$(MAKE) gen-strings

gen-openapi: ## Xuất api/API_SPEC.yaml từ SpringDoc 3.x (không cần DB)
	mise exec -- ./gradlew :app:generateOpenApiSpec

gen-web: ## Sinh TypeScript types và TanStack Query hooks cho apps/web bằng Orval
	mise exec -- pnpm --dir apps/web gen:api

gen-tokens: ## Sinh CSS tokens, icons (web) và Swift tokens (iOS) từ packages/design-tokens
	mise exec -- pnpm --dir apps/web tokens
	mise exec -- pnpm --dir apps/web icons
	mise exec -- node packages/design-tokens/build-swift.mjs

gen-strings: ## Sinh String Catalog (Localizable.xcstrings) cho iOS
	python3 apps/ios/scripts/strings.py

infra-up: ## Khởi động PostgreSQL, Redis, MinIO, Mailpit local
	docker compose -f infra/docker-compose.yml up -d

infra-down: ## Dừng hạ tầng local
	docker compose -f infra/docker-compose.yml down

backend-run: ## Chạy backend với profile local
	mise exec -- ./gradlew :app:bootRun --args='--spring.profiles.active=local'

backend-build: ## Build và chạy toàn bộ kiểm tra backend (test, ArchUnit, ktlint, detekt)
	mise exec -- ./gradlew build

backend-test: ## Chạy test backend
	mise exec -- ./gradlew test

backend-lint: ## Chạy ktlintCheck và detekt
	mise exec -- ./gradlew ktlintCheck detekt

backend-format: ## Format toàn bộ mã Kotlin theo ktlint
	mise exec -- ./gradlew ktlintFormat

web-install: ## Cài đặt dependencies cho apps/web
	mise exec -- pnpm --dir apps/web install

web-dev: ## Chạy dev server Next.js
	mise exec -- pnpm --dir apps/web dev

web-build: ## Kiểm tra typecheck và build bản production Next.js
	mise exec -- pnpm --dir apps/web exec tsc --noEmit
	mise exec -- pnpm --dir apps/web build

web-test: ## Chạy unit test Vitest cho apps/web
	mise exec -- pnpm --dir apps/web test

web-e2e: ## Chạy Playwright E2E với stub backend
	mise exec -- pnpm --dir apps/web test:e2e

web-lint: ## Chạy ESLint cho apps/web
	mise exec -- pnpm --dir apps/web lint

ios-build: ## Build app iOS (tự kích hoạt swift-openapi-generator plugin)
	@DEVELOPER_DIR="$${DEVELOPER_DIR:-$$(python3 .github/scripts/select_xcode.py)}" \
		xcodebuild -project apps/ios/EnglishUnlocked/EnglishUnlocked.xcodeproj \
		-scheme EnglishUnlocked \
		-destination 'generic/platform=iOS Simulator' \
		-skipPackagePluginValidation \
		CODE_SIGNING_ALLOWED=NO build

ios-test: ## Chạy test iOS trên simulator ổn định sẵn có
	@DEVELOPER_DIR="$${DEVELOPER_DIR:-$$(python3 .github/scripts/select_xcode.py)}"; \
	export DEVELOPER_DIR; \
	SDK="$$(xcrun --sdk iphonesimulator --show-sdk-version)"; \
	SIM="$${SIMULATOR_ID:-$$(xcrun simctl list -j devices runtimes available | python3 .github/scripts/select_simulator.py "$$SDK")}"; \
	xcodebuild test -project apps/ios/EnglishUnlocked/EnglishUnlocked.xcodeproj \
		-scheme EnglishUnlocked \
		-destination "platform=iOS Simulator,id=$$SIM" \
		-skipPackagePluginValidation \
		CODE_SIGN_IDENTITY=- DEVELOPMENT_TEAM=""

ios-ci: ## Chạy script CI đầy đủ cho iOS (test + Release check)
	.github/scripts/ios-ci.sh

check-ci: ## Kiểm tra cấu hình CI, hooks và bộ test evaluation
	python3 -m unittest discover -s tests/ci -v
	python3 -m unittest discover -s .claude/hooks -p 'test_*.py' -v
	python3 -m unittest discover -s tests/evaluation -v

shell-lint: ## Kiểm tra toàn bộ script shell (*.sh) bằng ShellCheck
	mise exec -- .github/scripts/shell-lint.sh

verify: check-ci shell-lint backend-build web-lint web-test web-build ## Chạy toàn bộ kiểm tra chính (CI config, shell scripts, backend, web)
