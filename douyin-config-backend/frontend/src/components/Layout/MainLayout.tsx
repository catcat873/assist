/**
 * 主布局组件
 */
import { Layout, Menu, Button, Space, Typography, Tooltip, message, Modal } from 'antd';
import { Outlet, useNavigate, useLocation } from 'react-router-dom';
import {
  SearchOutlined,
  MessageOutlined,
  StarOutlined,
  SafetyOutlined,
  WechatOutlined,
  BookOutlined,
  KeyOutlined,
  LogoutOutlined,
  CopyOutlined,
  UserOutlined,
} from '@ant-design/icons';
import { authStorage } from '@/api/auth';

const { Sider, Content, Header } = Layout;
const { Text } = Typography;

export const MainLayout = () => {
  const navigate = useNavigate();
  const location = useLocation();
  const isLicensePortal = import.meta.env.VITE_LICENSE_PORTAL === 'true';
  const user = authStorage.getUser();

  const menuItems = isLicensePortal
    ? [{ key: '/keywords', icon: <KeyOutlined />, label: '激活码管理' }]
    : [
        { key: '/keywords', icon: <SearchOutlined />, label: '搜索关键词' },
        { key: '/scripts', icon: <MessageOutlined />, label: '话术模板' },
        { key: '/intent-keywords', icon: <StarOutlined />, label: '意向关键词' },
        { key: '/risk-control', icon: <SafetyOutlined />, label: '风控配置' },
        { key: '/wechat', icon: <WechatOutlined />, label: '微信配置' },
      ];

  const handleLogout = () => {
    authStorage.clear();
    navigate('/login', { replace: true });
  };

  const fallbackCopy = (text: string) => {
    const el = document.createElement('textarea');
    el.value = text;
    el.style.position = 'fixed';
    el.style.opacity = '0';
    document.body.appendChild(el);
    el.focus();
    el.select();
    const ok = document.execCommand('copy');
    document.body.removeChild(el);
    if (ok) message.success('绑定码已复制到剪贴板');
    else message.warning('自动复制失败，请手动长按选中文字复制');
  };

  const handleShowCode = () => {
    if (!user) return;
    Modal.info({
      title: '我的绑定码',
      content: (
        <div style={{ textAlign: 'center', padding: '16px 0' }}>
          <Text style={{ fontSize: 18, fontFamily: 'monospace', letterSpacing: 2, userSelect: 'all' }}>
            {user.activation_code}
          </Text>
          <br />
          <Text type="secondary" style={{ fontSize: 12, marginTop: 8, display: 'block' }}>
            将此绑定码填入手机端 APP 设置 → 绑定码，即可同步此账号配置
          </Text>
        </div>
      ),
      okText: '复制绑定码',
      onOk: () => {
        const code = user.activation_code;
        // navigator.clipboard 需要 HTTPS，HTTP 环境用 execCommand 降级
        if (navigator.clipboard && window.isSecureContext) {
          navigator.clipboard.writeText(code).then(() => {
            message.success('绑定码已复制到剪贴板');
          }).catch(() => fallbackCopy(code));
        } else {
          fallbackCopy(code);
        }
      },
    });
  };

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
            <Space>
              <Button
                type="link"
                icon={<BookOutlined />}
                href="/usage-guide.html"
                target="_blank"
                rel="noopener noreferrer"
              >
                使用文档
              </Button>
              {user && (
                <>
                  <Tooltip title="点击查看/复制绑定码">
                    <Button type="text" icon={<CopyOutlined />} onClick={handleShowCode}>
                      <Text style={{ fontSize: 13 }}>
                        <UserOutlined style={{ marginRight: 4 }} />
                        {user.username}
                      </Text>
                    </Button>
                  </Tooltip>
                  <Button type="text" icon={<LogoutOutlined />} onClick={handleLogout}>
                    退出
                  </Button>
                </>
              )}
            </Space>
          </div>
        </Header>
        <Content style={{ margin: '24px', background: '#fff', padding: 24, minHeight: 280 }}>
          <Outlet />
        </Content>
      </Layout>
    </Layout>
  );
};
