import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import { createAppServer } from '../src/server.js';

let server;
let baseUrl;

before(async () => {
  server = createAppServer();
  await new Promise((resolve, reject) => {
    server.once('error', reject);
    server.listen(0, '127.0.0.1', resolve);
  });
  const address = server.address();
  baseUrl = `http://127.0.0.1:${address.port}`;
});

after(async () => {
  if (server?.listening) {
    await new Promise((resolve, reject) => {
      server.close(error => error ? reject(error) : resolve());
    });
  }
});

test('GET / returns Hello, World!', async () => {
  const response = await fetch(`${baseUrl}/`);
  assert.equal(response.status, 200);
  assert.match(response.headers.get('content-type'), /^text\/plain/);
  assert.equal(await response.text(), 'Hello, World!\n');
});

test('GET /health returns JSON status ok', async () => {
  const response = await fetch(`${baseUrl}/health`);
  assert.equal(response.status, 200);
  assert.match(response.headers.get('content-type'), /^application\/json/);
  assert.deepEqual(await response.json(), { status: 'ok' });
});

test('unknown route returns JSON 404', async () => {
  const response = await fetch(`${baseUrl}/unknown`);
  assert.equal(response.status, 404);
  assert.match(response.headers.get('content-type'), /^application\/json/);
  assert.deepEqual(await response.json(), { error: 'Not Found' });
});

// Non-GET methods on existing routes return 404 (not 405 - this is current behavior)
test('POST / returns 404', async () => {
  const response = await fetch(`${baseUrl}/`, { method: 'POST' });
  assert.equal(response.status, 404);
});

test('PUT / returns 404', async () => {
  const response = await fetch(`${baseUrl}/`, { method: 'PUT' });
  assert.equal(response.status, 404);
});

test('PATCH / returns 404', async () => {
  const response = await fetch(`${baseUrl}/`, { method: 'PATCH' });
  assert.equal(response.status, 404);
});

test('DELETE / returns 404', async () => {
  const response = await fetch(`${baseUrl}/`, { method: 'DELETE' });
  assert.equal(response.status, 404);
});

test('POST /health returns 404', async () => {
  const response = await fetch(`${baseUrl}/health`, { method: 'POST' });
  assert.equal(response.status, 404);
});

test('PUT /health returns 404', async () => {
  const response = await fetch(`${baseUrl}/health`, { method: 'PUT' });
  assert.equal(response.status, 404);
});

test('PATCH /health returns 404', async () => {
  const response = await fetch(`${baseUrl}/health`, { method: 'PATCH' });
  assert.equal(response.status, 404);
});

test('DELETE /health returns 404', async () => {
  const response = await fetch(`${baseUrl}/health`, { method: 'DELETE' });
  assert.equal(response.status, 404);
});

// Query strings on existing routes - current behavior: returns 404 (exact match only)
test('GET /?name=test returns 404 (exact URL match)', async () => {
  const response = await fetch(`${baseUrl}/?name=test`);
  assert.equal(response.status, 404);
  assert.match(response.headers.get('content-type'), /^application\/json/);
  assert.deepEqual(await response.json(), { error: 'Not Found' });
});

test('GET /health?q=probe returns 404 (exact URL match)', async () => {
  const response = await fetch(`${baseUrl}/health?q=probe`);
  assert.equal(response.status, 404);
  assert.match(response.headers.get('content-type'), /^application\/json/);
  assert.deepEqual(await response.json(), { error: 'Not Found' });
});

// 404 response body and content type
test('unknown route with query string returns JSON 404', async () => {
  const response = await fetch(`${baseUrl}/unknown?foo=bar`);
  assert.equal(response.status, 404);
  assert.match(response.headers.get('content-type'), /^application\/json/);
  const data = await response.json();
  assert.deepEqual(data, { error: 'Not Found' });
});

test('unknown route with trailing slash returns JSON 404', async () => {
  const response = await fetch(`${baseUrl}/unknown/`);
  assert.equal(response.status, 404);
  assert.match(response.headers.get('content-type'), /^application\/json/);
});

// Root path / is the canonical endpoint (not a trailing-slash variant)
test('GET / returns 200', async () => {
  const response = await fetch(`${baseUrl}/`);
  assert.equal(response.status, 200);
});

test('GET /health with trailing slash returns 404', async () => {
  const response = await fetch(`${baseUrl}/health/`);
  assert.equal(response.status, 404);
  assert.match(response.headers.get('content-type'), /^application\/json/);
  assert.deepEqual(await response.json(), { error: 'Not Found' });
});

// Multiple concurrent requests
test('concurrent requests all return correct responses', async () => {
  const urls = [
    `${baseUrl}/`,
    `${baseUrl}/health`,
    `${baseUrl}/unknown`,
  ];
  const responses = await Promise.all(urls.map(url => fetch(url)));

  // Check / returns 200
  assert.equal(responses[0].status, 200);
  assert.equal(await responses[0].text(), 'Hello, World!\n');

  // Check /health returns 200 JSON
  assert.equal(responses[1].status, 200);
  assert.match(responses[1].headers.get('content-type'), /^application\/json/);
  assert.deepEqual(await responses[1].json(), { status: 'ok' });

  // Check unknown returns 404
  assert.equal(responses[2].status, 404);
  assert.match(responses[2].headers.get('content-type'), /^application\/json/);
});

// Additional edge cases
test('HEAD / returns 404', async () => {
  const response = await fetch(`${baseUrl}/`, { method: 'HEAD' });
  assert.equal(response.status, 404);
});

test('OPTIONS / returns 404', async () => {
  const response = await fetch(`${baseUrl}/`, { method: 'OPTIONS' });
  assert.equal(response.status, 404);
});

test('404 response has correct content-type', async () => {
  const response = await fetch(`${baseUrl}/anything`);
  assert.equal(response.status, 404);
  const contentType = response.headers.get('content-type');
  assert.match(contentType, /^application\/json/);
});

test('404 response body is valid JSON with error field', async () => {
  const response = await fetch(`${baseUrl}/missing`);
  const data = await response.json();
  assert.ok('error' in data);
  assert.equal(data.error, 'Not Found');
});