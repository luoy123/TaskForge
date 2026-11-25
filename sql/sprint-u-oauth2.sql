-- Sprint U4：OAuth2 客户端补 redirect_uri + 联调 demo 客户端
-- 列已存在时跳过 ALTER

ALTER TABLE `pmhub_oauth2_client`
  ADD COLUMN `redirect_uri` varchar(512) NULL COMMENT '授权回调地址（精确匹配）' AFTER `img`;

-- 联调专用；上线前改掉 secret
INSERT INTO `pmhub_oauth2_client` (`id`, `client_name`, `client_id`, `client_secret`, `img`, `redirect_uri`)
SELECT REPLACE(UUID(), '-', ''), 'Demo Client', 'demo', 'demo-secret', NULL, 'http://127.0.0.1:5500/callback.html'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `pmhub_oauth2_client` WHERE `client_id` = 'demo');
