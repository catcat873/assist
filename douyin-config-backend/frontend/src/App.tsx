/**
 * 应用根组件
 */
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { ConfigProvider } from 'antd';
import zhCN from 'antd/locale/zh_CN';
import { MainLayout } from '@/components/Layout/MainLayout';
import { KeywordsPage } from '@/pages/Keywords';
import { ScriptsPage } from '@/pages/Scripts';
import { IntentKeywordsPage } from '@/pages/IntentKeywords';
import { RiskControlPage } from '@/pages/RiskControl';
import { WechatPage } from '@/pages/Wechat';
import { LicensePage } from '@/pages/License';
import { LoginPage } from '@/pages/Login';
import { authStorage } from '@/api/auth';

/** 已登录才能进入，否则跳登录页 */
const RequireAuth = ({ children }: { children: JSX.Element }) => {
  if (!authStorage.isLoggedIn()) {
    return <Navigate to="/login" replace />;
  }
  return children;
};

function App() {
  const isLicensePortal = import.meta.env.VITE_LICENSE_PORTAL === 'true';
  const homePath = '/keywords';
  const keywordsElement = isLicensePortal ? <LicensePage /> : <KeywordsPage />;

  return (
    <ConfigProvider locale={zhCN}>
      <BrowserRouter>
        <Routes>
          {/* 公开路由 */}
          <Route path="/login" element={<LoginPage />} />

          {/* 受保护路由 */}
          <Route
            path="/"
            element={
              <RequireAuth>
                <MainLayout />
              </RequireAuth>
            }
          >
            <Route index element={<Navigate to={homePath} replace />} />
            <Route path="keywords" element={keywordsElement} />
            <Route path="scripts" element={<ScriptsPage />} />
            <Route path="intent-keywords" element={<IntentKeywordsPage />} />
            <Route path="risk-control" element={<RiskControlPage />} />
            <Route path="wechat" element={<WechatPage />} />
            {isLicensePortal ? (
              <Route path="license" element={<Navigate to="/keywords" replace />} />
            ) : null}
          </Route>

          {/* 其他路径重定向 */}
          <Route path="*" element={<Navigate to={homePath} replace />} />
        </Routes>
      </BrowserRouter>
    </ConfigProvider>
  );
}

export default App;
