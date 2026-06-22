/**
 * 主布局组件
 */
import { Layout, Menu, Button } from 'antd';
import { Outlet, useNavigate, useLocation } from 'react-router-dom';
import {
  SearchOutlined,
  MessageOutlined,
  StarOutlined,
  SafetyOutlined,
  WechatOutlined,
  BookOutlined,
} from '@ant-design/icons';

const { Sider, Content, Header } = Layout;

export const MainLayout = () => {
  const navigate = useNavigate();
  const location = useLocation();

  const menuItems = [
    {
      key: '/keywords',
      icon: <SearchOutlined />,
      label: '搜索关键词',
    },
    {
      key: '/scripts',
      icon: <MessageOutlined />,
      label: '话术模板',
    },
    {
      key: '/intent-keywords',
      icon: <StarOutlined />,
      label: '意向关键词',
    },
    {
      key: '/risk-control',
      icon: <SafetyOutlined />,
      label: '风控配置',
    },
    {
      key: '/wechat',
      icon: <WechatOutlined />,
      label: '微信配置',
    },
  ];

  return (
    <Layout style={{ minHeight: '100vh' }}>
      <Sider theme="dark" width={200}>
        <div
          style={{
            height: 64,
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            color: 'white',
            fontSize: 16,
            fontWeight: 'bold',
          }}
        >
          抖音配置管理
        </div>
        <Menu
          theme="dark"
          mode="inline"
          selectedKeys={[location.pathname]}
          items={menuItems}
          onClick={({ key }) => navigate(key)}
        />
      </Sider>
      <Layout>
        <Header style={{ background: '#fff', padding: '0 24px' }}>
          <div
            style={{
              height: '100%',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'space-between',
            }}
          >
            <h2 style={{ margin: 0 }}>抖音自动化配置管理后台</h2>
            <Button
              type="link"
              icon={<BookOutlined />}
              href="/usage-guide.html"
              target="_blank"
              rel="noopener noreferrer"
            >
              使用文档
            </Button>
          </div>
        </Header>
        <Content style={{ margin: '24px', background: '#fff', padding: 24, minHeight: 280 }}>
          <Outlet />
        </Content>
      </Layout>
    </Layout>
  );
};
