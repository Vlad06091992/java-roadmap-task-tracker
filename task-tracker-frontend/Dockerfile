# ---------- Stage 1: сборка ----------
FROM node:24.15.0-alpine AS builder

WORKDIR /app

# Сначала копируем только манифесты — для кэширования слоёв
COPY package.json package-lock.json ./

# Чистая установка зависимостей (без dev-мусора в финале не нужно, но нужен для сборки)
RUN npm ci

# Копируем исходники и собираем
COPY . .
RUN npm run build

# ---------- Stage 2: рантайм ----------
FROM nginx:1.27-alpine

# Свой конфиг nginx (см. ниже)
COPY nginx.conf /etc/nginx/conf.d/default.conf

# Копируем собранную статику
# ВАЖНО: путь dist/<project-name>/browser — уточни под свой angular.json
COPY --from=builder /app/dist/task-tracker-frontend/browser /usr/share/nginx/html

EXPOSE 80

CMD ["nginx", "-g", "daemon off;"]
