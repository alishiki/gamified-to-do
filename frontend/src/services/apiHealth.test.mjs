import assert from "node:assert/strict";
import { test } from "node:test";
import {
  ApiHealthError,
  checkApiHealthWithRetries,
  getApiHealth,
} from "./apiHealth.ts";

const healthyResponse = {
  status: "UP",
  service: "gamified-to-do",
};

test("AC-009: consulta o endpoint de saúde tipado com a URL configurada", async () => {
  let requestUrl;

  const result = await getApiHealth(
    undefined,
    "https://api.example.test/",
    async (url) => {
      requestUrl = url;
      return Response.json(healthyResponse);
    },
  );

  assert.equal(requestUrl, "https://api.example.test/api/v1/health");
  assert.deepEqual(result, healthyResponse);
});

test("AC-009: trata HTTP 503 como indisponibilidade temporária", async () => {
  await assert.rejects(
    getApiHealth(undefined, "https://api.example.test", async () => {
      return new Response(null, { status: 503 });
    }),
    ApiHealthError,
  );
});

test("AC-009: rejeita resposta de saúde incompatível com o contrato", async () => {
  await assert.rejects(
    getApiHealth(undefined, "https://api.example.test", async () => {
      return Response.json({ status: "UP", service: "outro-servico" });
    }),
    ApiHealthError,
  );
});

test("AC-009: realiza três tentativas com esperas progressivas de 2 e 4 segundos", async () => {
  let attempts = 0;
  const delays = [];
  const result = await checkApiHealthWithRetries(
    new AbortController().signal,
    async () => {
      attempts += 1;
      if (attempts < 3) {
        throw new ApiHealthError("API indisponível.");
      }
      return healthyResponse;
    },
    async (delay) => delays.push(delay),
  );

  assert.deepEqual(result, healthyResponse);
  assert.equal(attempts, 3);
  assert.deepEqual(delays, [2000, 4000]);
});

test("AC-009: encerra após três falhas e propaga o último erro", async () => {
  let attempts = 0;
  const finalError = new ApiHealthError("API indisponível.");

  await assert.rejects(
    checkApiHealthWithRetries(
      new AbortController().signal,
      async () => {
        attempts += 1;
        throw finalError;
      },
      async () => {},
    ),
    (error) => error === finalError,
  );

  assert.equal(attempts, 3);
});
