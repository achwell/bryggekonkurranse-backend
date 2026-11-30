(async function (request) {
  const url = new URL(request.url, window.location.href);
  const versionedApi = /\/api\/v[0-9]+(?:\.[0-9]+){0,2}\//.exec(url.pathname);
  if (url.origin !== window.location.origin || !versionedApi) return request;

  request.credentials = 'same-origin';
  const method = (request.method || 'GET').toUpperCase();
  if (['GET', 'HEAD', 'OPTIONS', 'TRACE'].includes(method)) return request;

  const apiRoot = url.pathname.slice(0, versionedApi.index) + versionedApi[0];
  const csrf = await fetch(apiRoot + 'auth/csrf', {
    credentials: 'same-origin',
    cache: 'no-store',
  });
  if (!csrf.ok) throw new Error('Kunne ikke hente CSRF-token (HTTP ' + csrf.status + ').');

  const { headerName, token } = await csrf.json();
  request.headers = { ...request.headers, [headerName]: token };
  return request;
})
