import { createServer } from 'node:http';

const GEMINI_MODEL = process.env.GEMINI_MODEL || 'gemini-3.5-flash-lite';
const MAX_BODY_SIZE = 16 * 1024;

function sendJson(res, status, data) {
  res.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Cache-Control': 'no-store'
  });
  res.end(JSON.stringify(data) + '\n');
}

async function readJson(req) {
  let body = '';
  let size = 0;

  for await (const chunk of req) {
    size += chunk.length;

    if (size > MAX_BODY_SIZE) {
      const error = new Error('Request too large');
      error.status = 413;
      throw error;
    }

    body += chunk.toString('utf8');
  }

  try {
    return JSON.parse(body);
  } catch {
    const error = new Error('Invalid JSON');
    error.status = 400;
    throw error;
  }
}

async function askGemini(message) {
  const apiKey = process.env.GEMINI_API_KEY;

  if (!apiKey) {
    const error = new Error('Gemini API key is not configured');
    error.status = 503;
    throw error;
  }

  const response = await fetch(
    `https://generativelanguage.googleapis.com/v1beta/models/${GEMINI_MODEL}:generateContent`,
    {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'x-goog-api-key': apiKey
      },
      body: JSON.stringify({
        contents: [{
          role: 'user',
          parts: [{ text: message }]
        }],
        generationConfig: {
          temperature: 0.7,
          maxOutputTokens: 1024
        }
      }),
      signal: AbortSignal.timeout(30000)
    }
  );

  const data = await response.json().catch(() => ({}));

  if (!response.ok) {
    const error = new Error(
      data.error?.message || `Gemini API error: ${response.status}`
    );
    error.status = response.status === 429 ? 429 : 502;
    throw error;
  }

  const answer = data.candidates?.[0]?.content?.parts
    ?.map(part => part.text || '')
    .join('')
    .trim();

  if (!answer) {
    const error = new Error('Gemini returned no text response');
    error.status = 502;
    throw error;
  }

  return answer;
}

export function createAppServer() {
  return createServer(async (req, res) => {
    if (req.method === 'GET' && req.url === '/') {
      res.writeHead(200, {
        'Content-Type': 'text/plain; charset=utf-8'
      });
      res.end('Hello, World!\n');
      return;
    }

    if (req.method === 'GET' && req.url === '/health') {
      sendJson(res, 200, { status: 'ok' });
      return;
    }

    if (req.method === 'POST' && req.url === '/ai') {
      try {
        if (!req.headers['content-type']?.includes('application/json')) {
          sendJson(res, 415, { error: 'Content-Type must be application/json' });
          return;
        }

        const body = await readJson(req);
        const message = body.message;

        if (typeof message !== 'string' || !message.trim()) {
          sendJson(res, 400, { error: 'A non-empty message is required' });
          return;
        }

        if (message.length > 8000) {
          sendJson(res, 413, { error: 'Message is too long' });
          return;
        }

        const answer = await askGemini(message.trim());
        sendJson(res, 200, { answer });
      } catch (error) {
        const status = error.status || (
          error.name === 'TimeoutError' || error.name === 'AbortError'
            ? 504
            : 500
        );

        sendJson(res, status, {
          error: status >= 500 && status !== 503
            ? 'AI request failed'
            : error.message
        });
      }

      return;
    }

    sendJson(res, 404, { error: 'Not Found' });
  });
}
