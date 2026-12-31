# Build from the repository root: the image needs api/openapi.yaml too.
FROM node:24.24.0-alpine3.25 AS build
WORKDIR /src/frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci --no-audit --no-fund
COPY api ../api
COPY frontend ./
RUN npm run build

FROM nginx/nginx-unprivileged:1.30.9-alpine3.24
# Security fixes that are newer than the base image. Docker caches this step: build with --no-cache to get the latest.
# Only this step needs root, nginx itself runs as user 101.
USER root
RUN apk upgrade --no-cache
USER 101
COPY frontend/nginx.conf /etc/nginx/templates/default.conf.template
COPY --from=build /src/frontend/dist/paper-trail/browser /usr/share/nginx/html
EXPOSE 8080
HEALTHCHECK --interval=3s --timeout=3s --retries=10 CMD ["wget", "-q", "-O", "/dev/null", "http://127.0.0.1:8080/config.json"]
