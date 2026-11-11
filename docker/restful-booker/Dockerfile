# Restful-Booker publishes only a floating "latest" image, so the service is built
# from a pinned upstream commit to keep test runs reproducible.
FROM node:24.22.2-alpine3.24

ARG BOOKER_COMMIT=619d03162c050baae7d22fdcf983a22f9da6faed

WORKDIR /app

ADD https://github.com/mwinteringham/restful-booker/archive/${BOOKER_COMMIT}.tar.gz /tmp/booker.tar.gz

RUN tar -xzf /tmp/booker.tar.gz --strip-components=1 -C /app \
    && rm /tmp/booker.tar.gz \
    && npm ci --omit=dev

# SEED=true makes the service start with its built-in sample bookings, as "npm start" does upstream.
ENV SEED=true \
    PORT=3001

EXPOSE 3001

USER node

CMD ["node", "./bin/www"]
