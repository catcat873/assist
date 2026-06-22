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

function App() {
  return (
    <ConfigProvider locale={zhCN}>
      <BrowserRouter>
        <Routes>
          <Route path="/" element={<MainLayout />}>
            <Route index element={<Navigate to="/keywords" replace />} />
            <Route path="keywords" element={<KeywordsPage />} />
            <Route path="scripts" element={<ScriptsPage />} />
            <Route path="intent-keywords" element={<IntentKeywordsPage />} />
            <Route path="risk-control" element={<RiskControlPage />} />
            <Route path="wechat" element={<WechatPage />} />
          </Route>
        </Routes>
      </BrowserRouter>
    </ConfigProvider>
  );
}

export default App;
