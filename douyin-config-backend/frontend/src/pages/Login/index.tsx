/**
 * 登录页（仅登录，无注册入口）
 */
import { useState } from 'react';
import { Form, Input, Button, Card, Typography, Space } from 'antd';
import { UserOutlined, LockOutlined, BookOutlined } from '@ant-design/icons';
import { useNavigate } from 'react-router-dom';
import { authApi, authStorage } from '@/api/auth';
import { message } from 'antd';

const { Title } = Typography;

export const LoginPage = () => {
  const navigate = useNavigate();
  const [loading, setLoading] = useState(false);

  const handleLogin = async (values: { username: string; password: string }) => {
    setLoading(true);
    try {
      const result = await authApi.login(values.username, values.password);
      authStorage.saveAuth(result);
      message.success('登录成功');
      navigate('/', { replace: true });
    } catch {
      // 错误已在 client.ts 拦截器里处理
    } finally {
      setLoading(false);
    }
  };

  return (
    <div
      style={{
        minHeight: '100vh',
        background: 'linear-gradient(135deg, #1a1a2e 0%, #16213e 50%, #0f3460 100%)',
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
      }}
    >
      <Card
        style={{ width: 420, borderRadius: 12, boxShadow: '0 8px 32px rgba(0,0,0,0.3)' }}
        bodyStyle={{ padding: '32px 40px' }}
      >
        <Space direction="vertical" size={4} style={{ width: '100%', marginBottom: 28, textAlign: 'center' }}>
          <Title level={3} style={{ margin: 0 }}>抖音自动化配置后台</Title>
          <Button
            type="link"
            icon={<BookOutlined />}
            href="/usage-guide.html"
            target="_blank"
            rel="noopener noreferrer"
            style={{ padding: 0, fontSize: 13 }}
          >
            使用文档
          </Button>
        </Space>

        <Form layout="vertical" onFinish={handleLogin} autoComplete="off">
          <Form.Item name="username" rules={[{ required: true, message: '请输入用户名' }]}>
            <Input prefix={<UserOutlined />} placeholder="用户名" size="large" />
          </Form.Item>
          <Form.Item name="password" rules={[{ required: true, message: '请输入密码' }]}>
            <Input.Password prefix={<LockOutlined />} placeholder="密码" size="large" />
          </Form.Item>
          <Form.Item style={{ marginBottom: 0 }}>
            <Button type="primary" htmlType="submit" size="large" block loading={loading}>
              登录
            </Button>
          </Form.Item>
        </Form>
      </Card>
    </div>
  );
};
