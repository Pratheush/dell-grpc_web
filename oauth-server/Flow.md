#### **OAuth2 Authorization Server (oauth_server)** → authenticates users, issues tokens.

#### **Client (stock_trading_client)** → web app with Thymeleaf + gRPC client, obtains tokens from the OAuth2 server, then calls the gRPC resource server.

#### **Resource Server (stock_trading_server)** → gRPC unary service, validates tokens, returns stock data.

### 🔹 Flow of Your System
1. Client (stock_trading_client)
    * User opens your client app (HTML/JS frontend).
    * Client redirects user to OAuth2 server (http://localhost:8082/oauth2/authorize) for login.

2. OAuth2 Server (oauth_server)
    * Shows custom login page (/login).
    * Authenticates user against PostgreSQL DB (oauth_user table).
    * Issues authorization code → client exchanges it for access token.

3. Resource Server (stock_trading_server)
    * A gRPC server (unary calls).
    * Protected by Spring Security → requires valid JWT access token.
    * Client sends token → server validates token (roles, scopes).
    * Server fetches stock data (select * from stocks where stock_symbol=?) and returns result.

4. Client (stock_trading_client)
    * Receives gRPC response (stock details).
    * Displays data in HTML page (styled with CSS/JS).


🔹 Why Each Piece is Needed
1. application.properties → configures DB, OAuth2 client, server port, logging.
2. SecurityConfig → defines how requests are secured, which endpoints are public, and how login works.
3. CustomUserDetailsService → integrates your DB users into Spring Security.
4. PasswordEncoder → ensures passwords are stored/checked securely.
5. TokenCustomizer → ensures JWT contains roles/authorities for resource server authorization.
6. Two Filter Chains → separates OAuth2 server endpoints from normal app endpoints.

### **Validate the flow end‑to‑end:**

1. Client → OAuth2 server (authorization_code flow).
2. Client gets token → attaches token to gRPC stub.
3. gRPC server validates token → returns stock data.
4. Client maps response → shows in stocks.html.


### 🔹 Step‑by‑Step Flow
1. User starts at the client app (port 8081).
    * For example, they open http://localhost:8081/client/AMZN.
    * Since /client/** requires authentication (except /client/ root which you permitted), Spring Security checks if the user is logged in.
2. Spring Security sees no authentication.
   * It redirects the user to the login page you configured: "http://localhost:8081/oauth2/authorization/my-oidc-stock-trading-client"
   * This is the client‑side entry point that triggers the OAuth2 login flow.
3. Spring Security redirects to OAuth2 server (port 8082) for login.(Client redirects to the Authorization Server (port 8082))
   * The client builds an authorization request and sends the user to: "http://localhost:8082/oauth2/authorize?client_id=oidc-stock-trading-client&redirect_uri=http://localhost:8081/login/oauth2/code/my-oidc-stock-trading-client&response_type=code&scope=openid user.read
     "
   * The user sees the custom login page served by your oauth_server.
4. User logs in at the OAuth2 server.
   * Credentials are checked against PostgreSQL (oauth_user table).
   * If valid, the server issues an authorization code and redirects back to the client: http://localhost:8081/login/oauth2/code/my-oidc-stock-trading-client?code=XYZ
5. Client exchanges code for token.
   * Spring Security automatically calls the token endpoint (http://localhost:8082/oauth2/token) and stores the access token in the session.
6. Now the user can call /client/AMZN.
7. * The controller builds a gRPC request.
   * The BearerTokenAuthenticationInterceptor attaches the access token to the gRPC metadata.
   * The gRPC server (stock_trading_server on port 9090) validates the token and returns the stock data. 
8. Response is mapped to DTO and shown in stocks.html.


#### 🔹 Easy way to remember
* First call: http://localhost:8081/client/AMZN
* Redirect chain:
    1. Client → /oauth2/authorization/my-oidc-stock-trading-client
    2. OAuth2 server → /login (custom login page)
    3. Back to client → /login/oauth2/code/my-oidc-stock-trading-client

After login: user can access /client/AMZN and see stock data.



### 🔹 Flow Recap (Easy to Remember)
1. Client (stock_trading_client) → User requests /client/AMZN.
2. Client redirects to OAuth2 server (oauth_server) → user logs in, gets token.
3. Client attaches token to gRPC stub → calls GetStockPrice on resource server (stock_trading_server).
4. Resource server validates token using JWKS from oauth_server.
5. If valid → fetches stock from DB → returns StockPriceResponse.
6. Client maps response → shows in stocks.html.